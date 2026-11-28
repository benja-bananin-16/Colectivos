package cl.conatacoch.colectivos.conductor

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.data.SessionStore
import cl.conatacoch.colectivos.login.LoginActivity

class ProfileActivity : AppCompatActivity() {

    private lateinit var voiceFeedback: VoiceFeedback
    private lateinit var panicAlertController: PanicAlertController

    override fun onResume() {
        super.onResume()
        AccessibilityPreferences.applyTo(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)
        AccessibilityPreferences.applyTo(this)
        val sessionStore = SessionStore(this)
        voiceFeedback = VoiceFeedback(this)
        panicAlertController = PanicAlertController(this, this, sessionStore, voiceFeedback)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<View>(R.id.btn_accessibility_top)?.setOnClickListener {
            AccessibilityPreferences.showAccessibilityDialog(this)
        }
        setupBottomNav()
        setupPanicButton()
        setupButtons()
    }

    private fun setupButtons() {
        val btnUpdateDocs = findViewById<MaterialCardView>(R.id.btn_update_docs)
        btnUpdateDocs.setOnClickListener {
            Toast.makeText(this, "Subida de documentos disponible próximamente", Toast.LENGTH_SHORT).show()
        }

        val btnLogout = findViewById<MaterialCardView>(R.id.btn_logout)
        btnLogout.setOnClickListener {
            // Borrar sesión y token, luego navegar a LoginActivity
            val sessionStore = SessionStore(this)
            sessionStore.setTurnoActivo(false)
            cl.conatacoch.colectivos.data.AsientosManager.publicar(this, sessionStore)
            sessionStore.clearSession()

            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun setupBottomNav() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.selectedItemId = R.id.nav_profile

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_route -> {
                    startActivity(Intent(this, RouteActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_payments -> {
                    startActivity(Intent(this, PaymentsActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_profile -> true
                                R.id.nav_chat -> {
                    val intent = Intent(this, cl.conatacoch.colectivos.chat.CentralChatActivity::class.java)
                    intent.putExtra(cl.conatacoch.colectivos.chat.CentralChatActivity.EXTRA_ROL, "CONDUCTOR")
                    startActivity(intent)
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun setupPanicButton() {
        panicAlertController.bind(findViewById(R.id.btn_panic))
    }

    override fun onDestroy() {
        voiceFeedback.close()
        super.onDestroy()
    }
}
