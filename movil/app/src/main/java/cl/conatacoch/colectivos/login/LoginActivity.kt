package cl.conatacoch.colectivos.login

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.conductor.HomeActivity
import cl.conatacoch.colectivos.data.ApiClient
import cl.conatacoch.colectivos.data.LoginRequest
import cl.conatacoch.colectivos.data.SessionStore
import cl.conatacoch.colectivos.pasajero.ListaColectivosActivity

class LoginActivity : AppCompatActivity() {

    private companion object {
        // Solo para el modo offline (sin servidor); el backend no las acepta como claves comodín
        val CLAVES_DEMO = setOf(
            "Conatacoch2026",
            "Conatacoch2026!",
            "DemoConductor2026!",
            "DemoPasajero2026!"
        )
    }

    private lateinit var sessionStore: SessionStore
    private lateinit var pbLoading: ProgressBar
    private lateinit var btnLogin: MaterialButton
    private lateinit var btnDemoConductor: MaterialButton
    private lateinit var btnDemoPasajero: MaterialButton
    private lateinit var etRut: TextInputEditText
    private lateinit var etPass: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        sessionStore = SessionStore(this)

        pbLoading = findViewById(R.id.pb_loading)
        btnLogin = findViewById(R.id.btn_login)
        btnDemoConductor = findViewById(R.id.btn_demo_conductor)
        btnDemoPasajero = findViewById(R.id.btn_demo_pasajero)
        val btnFillDev = findViewById<MaterialButton>(R.id.btn_fill_dev)
        etRut = findViewById(R.id.et_rut)
        etPass = findViewById(R.id.et_pass)

        // Botón 1: «Entrar» (Valida contra la API real o credenciales demo)
        btnLogin.setOnClickListener {
            val rutRaw = etRut.text.toString().trim()
            val pass = etPass.text.toString().trim()

            if (rutRaw.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Por favor ingrese su RUT y contraseña", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val rut = cl.conatacoch.colectivos.utils.DataSanitizer.formatRut(rutRaw)
            ejecutarLoginReal(rut, pass)
        }

        // Botón 2: «Entrar como demo (conductor)»
        btnDemoConductor.setOnClickListener {
            ejecutarDemoConductor()
        }

        // Botón 3: «Pedir un colectivo» (pasajero)
        btnDemoPasajero.setOnClickListener {
            entrarComoPasajero()
        }

        // Ayuda de desarrollo: autocompletar credenciales válidas
        btnFillDev.setOnClickListener {
            etRut.setText("11.111.111-1")
            etPass.setText("DemoConductor2026!")
        }
    }

    private fun setLoading(isLoading: Boolean) {
        pbLoading.visibility = if (isLoading) View.VISIBLE else View.GONE
        btnLogin.isEnabled = !isLoading
        btnDemoConductor.isEnabled = !isLoading
        btnDemoPasajero.isEnabled = !isLoading
    }

    private fun ejecutarLoginReal(rut: String, pass: String) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    ApiClient.service.login(LoginRequest(rut = rut, password = pass))
                }

                if (response.isSuccessful && response.body() != null) {
                    val auth = response.body()!!
                    val rol = auth.usuario.rol?.uppercase() ?: "CONDUCTOR"

                    sessionStore.saveSession(
                        token = auth.token,
                        rol = rol,
                        nombre = auth.usuario.nombreCompleto ?: auth.usuario.nombre,
                        rut = auth.usuario.rut
                    )

                    redirigirPorRol(rol)
                } else if (response.code() >= 500) {
                    verificarLoginFallback(rut, pass)
                } else {
                    // El servidor respondió y rechazó el ingreso: no usar el modo offline
                    setLoading(false)
                    val mensaje = when (response.code()) {
                        401 -> "RUT o contraseña incorrectos"
                        403 -> "El usuario se encuentra inactivo"
                        else -> "No fue posible iniciar sesión (error ${response.code()})"
                    }
                    Toast.makeText(this@LoginActivity, mensaje, Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                verificarLoginFallback(rut, pass)
            }
        }
    }

    private fun verificarLoginFallback(rut: String, pass: String) {
        setLoading(false)
        // Modo offline (sin conexión o error del servidor): solo con las claves de demostración
        if (pass !in CLAVES_DEMO) {
            Toast.makeText(this, "Credenciales inválidas o servidor no disponible", Toast.LENGTH_LONG).show()
            return
        }

        if (rut.contains("22.222.222") || rut.contains("pasajero")) {
            sessionStore.saveSession("token_pasajero_offline", "PASAJERO")
            Toast.makeText(this, "Sesión Pasajero iniciada (Modo Offline)", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, ListaColectivosActivity::class.java))
            finish()
        } else if (rut.contains("11.111.111") || rut.contains("14.832.195") || rut.contains("rodrigo")) {
            sessionStore.saveSession("token_conductor_rodrigo", "CONDUCTOR", "Rodrigo Andrés Venegas Soto", "14.832.195-3")
            Toast.makeText(this, "Sesión Conductor Rodrigo Venegas iniciada", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        } else if (rut.contains("16.294") || rut.contains("tapia") || rut.contains("carlos")) {
            sessionStore.saveSession("token_conductor_carlos", "CONDUCTOR", "Carlos Mauricio Tapia Castillo", "16.294.508-K")
            Toast.makeText(this, "Sesión Conductor Carlos Tapia iniciada", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        } else if (rut.contains("18.105") || rut.contains("fuentes") || rut.contains("alejandra")) {
            sessionStore.saveSession("token_conductor_alejandra", "CONDUCTOR", "Alejandra Mariela Fuentes Vergara", "18.105.772-4")
            Toast.makeText(this, "Sesión Conductora Alejandra Fuentes iniciada", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        } else {
            Toast.makeText(this, "Credenciales inválidas o servidor no disponible", Toast.LENGTH_LONG).show()
        }
    }

    private fun ejecutarDemoConductor() {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    ApiClient.service.loginDemoConductor()
                }

                if (response.isSuccessful && response.body() != null) {
                    val auth = response.body()!!
                    sessionStore.saveSession(
                        token = auth.token,
                        rol = "CONDUCTOR",
                        nombre = auth.usuario.nombreCompleto ?: "Rodrigo Andrés Venegas Soto",
                        rut = auth.usuario.rut ?: "14.832.195-3"
                    )
                    Toast.makeText(this@LoginActivity, "Conectado al backend oficial", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@LoginActivity, HomeActivity::class.java))
                    finish()
                } else {
                    iniciarDemoConductorLocal()
                }
            } catch (_: Exception) {
                iniciarDemoConductorLocal()
            }
        }
    }

    private fun iniciarDemoConductorLocal() {
        setLoading(false)
        sessionStore.saveSession(
            token = "token_demo_conductor_local",
            rol = "CONDUCTOR",
            nombre = "Rodrigo Andrés Venegas Soto",
            rut = "14.832.195-3"
        )
        Toast.makeText(this, "Modo Demo Conductor iniciado", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    /** El pasajero es anónimo: no tiene cuenta ni nombre, solo pide un colectivo. */
    private fun entrarComoPasajero() {
        sessionStore.saveSession(token = "token_pasajero_anonimo", rol = "PASAJERO")
        redirigirPorRol("PASAJERO")
    }

    private fun redirigirPorRol(rol: String) {
        if (rol == "PASAJERO") {
            startActivity(Intent(this, ListaColectivosActivity::class.java))
        } else {
            startActivity(Intent(this, HomeActivity::class.java))
        }
        finish()
    }
}
