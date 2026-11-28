# Graph Report - Colectivos  (2026-11-27)

## Corpus Check
- Large corpus: 123 files · ~1,456,513 words. Semantic extraction will be expensive (many Claude tokens). Consider running on a subfolder.

## Summary
- 940 nodes · 2080 edges · 57 communities (31 shown, 26 thin omitted)
- Extraction: 94% EXTRACTED · 6% INFERRED · 0% AMBIGUOUS · INFERRED: 129 edges (avg confidence: 0.92)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Driver Activity Screens
- Mobile API Client and Chat
- Web Admin Panel
- Passenger Vehicle List and Map
- Data Sanitizing and Tests
- Project Documentation
- Demo Data Seeding
- Voice Commands
- Driver Home Shift Actions
- Backend Users and Login
- Accessibility and Profile
- Incidents API
- Mobile Session Storage
- Vehicles API
- Transit Lines API
- Ride Requests Manager
- Mobile Login Screen
- Drivers and Vehicles Data
- Operations API and Permissions
- Driver Route Screen
- Finance API
- Trips API
- Django App Configs
- Messages and Shifts Data
- Django Server Settings
- Payments and Voice Feedback
- Drivers API
- Users and Demo Login
- Panic Alerts API
- Session Token Authentication
- Android Launcher Icons
- Mobile Panic Button
- Web Icon Sprite
- Web Lint Rules
- Driver Chat Screenshot
- Trip Ratings Data
- Finance Serializers
- Web Logos and Images
- React logo

## God Nodes (most connected - your core abstractions)
1. `SessionStore` - 49 edges
2. `Usuario` - 32 edges
3. `HomeActivity` - 30 edges
4. `Conductor` - 29 edges
5. `Movil` - 26 edges
6. `CentralChatActivity` - 22 edges
7. `Linea` - 21 edges
8. `RouteActivity` - 21 edges
9. `VoiceCommandManager` - 20 edges
10. `ListaColectivosActivity` - 20 edges

## Surprising Connections (you probably didn't know these)
- `luis/index.html (punto de entrada web, luisg_frontadmin)` --conceptually_related_to--> `Módulo luis/ (Panel web de administración React + Vite)`  [INFERRED]
  luis/index.html → README.md
- `Plantilla React + Vite con HMR y Oxlint` --conceptually_related_to--> `Módulo luis/ (Panel web de administración React + Vite)`  [INFERRED]
  luis/README.md → README.md
- `Colectivos Backend README` --conceptually_related_to--> `Módulo backend/ (API REST y base de datos)`  [INFERRED]
  backend/README.md → README.md
- `App Móvil Colectivos README` --conceptually_related_to--> `Módulo movil/ (App móvil Android en Kotlin, Retrofit 2, osmdroid)`  [INFERRED]
  movil/README.md → README.md
- `Módulo Conductor (turno, recorrido, navegación, cobro, alerta de pánico)` --conceptually_related_to--> `POST /api/panic/ (alertas de pánico)`  [INFERRED]
  README.md → backend/README.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Plataforma de tres módulos (backend, móvil, panel web)** — readme_backend_api, readme_movil_app, readme_luis_admin_panel [EXTRACTED 1.00]
- **Conexión de desarrollo entre app móvil y backend** — movil_readme_arranque_backend, movil_readme_adb_reverse, movil_readme_base_url, backend_readme_puerto_8010 [INFERRED 0.85]
- **Flujo de acceso demo** — readme_acceso_demo, backend_readme_auth_endpoints, movil_readme_credenciales_prueba, backend_readme_token_auth [INFERRED 0.75]
- **Android launcher icon density set** — movil_app_src_main_res_mipmap_hdpi_ic_launcher_icon, movil_app_src_main_res_mipmap_hdpi_ic_launcher_round_icon, movil_app_src_main_res_mipmap_mdpi_ic_launcher_icon, movil_app_src_main_res_mipmap_mdpi_ic_launcher_round_icon, movil_app_src_main_res_mipmap_xhdpi_ic_launcher_icon, movil_app_src_main_res_mipmap_xhdpi_ic_launcher_round_icon, movil_app_src_main_res_mipmap_xxhdpi_ic_launcher_icon, movil_app_src_main_res_mipmap_xxhdpi_ic_launcher_round_icon, movil_app_src_main_res_mipmap_xxxhdpi_ic_launcher_icon, movil_app_src_main_res_mipmap_xxxhdpi_ic_launcher_round_icon [INFERRED 0.95]
- **Vite and React web frontend visual assets** — luis_public_favicon_favicon, luis_public_icons_sprite, luis_src_assets_hero_layers_illustration, luis_src_assets_react_react_logo, luis_src_assets_vite_vite_logo [INFERRED 0.75]
- **Driver Central chat UI** — screenshot_central_chat_screen, screenshot_channel_selector, screenshot_quick_report_chips, screenshot_dispatch_messaging, screenshot_bottom_navigation [EXTRACTED 1.00]

## Communities (57 total, 26 thin omitted)

### Community 0 - "Driver Activity Screens"
Cohesion: 0.06
Nodes (3): CentralChatActivity, ApiClient, NotificationHelper

### Community 1 - "Mobile API Client and Chat"
Cohesion: 0.06
Nodes (18): MensajesAdapter, MensajeViewHolder, ActualizarEstadoViajeRequest, ApiService, AuthResponse, ConductorResponse, FallbackHostInterceptor, MensajeRequest (+10 more)

### Community 2 - "Web Admin Panel"
Cohesion: 0.06
Nodes (52): dependencies, lucide-react@^1.52.0, react@^19.2.8, react-dom@^19.2.8, recharts@^3.10.1, devDependencies, oxlint@^1.81.0, @types/react@^19.2.18 (+44 more)

### Community 3 - "Passenger Vehicle List and Map"
Cohesion: 0.06
Nodes (9): Colectivo, ColectivoRepository, ColectivoAdapter, ColectivoViewHolder, ListaColectivosActivity, TextWatcher, ParaderoConcurrente, LocationListener (+1 more)

### Community 4 - "Data Sanitizing and Tests"
Cohesion: 0.09
Nodes (12): Command, limpiar_patente(), limpiar_rut(), sanitizar_nombre(), sanitizar_patente(), sanitizar_rut(), sanitizar_telefono(), validar_formato_rut() (+4 more)

### Community 5 - "Project Documentation"
Cohesion: 0.06
Nodes (45): Colectivos Backend README, apps/conductores (Conductor, Móvil, Línea, Documento), apps/finanzas (Pago, Cuota, Tarifa), apps/incidentes (Incidente, Calificación), apps/operacion (Turno, Viaje, Asignación, AlertaPánico, Mensaje), apps/usuarios (Usuario, Sesión, Auth, login demo, seed), Endpoints /api/auth (login, demo conductor y pasajero, me), Django 5 + Django REST Framework (+37 more)

### Community 6 - "Demo Data Seeding"
Cohesion: 0.09
Nodes (7): Documento, Command, Cuota, Pago, Tarifa, UbicacionEmbedded, Command

### Community 7 - "Voice Commands"
Cohesion: 0.08
Nodes (12): VoiceAction, ACCEPT_PASSENGERS, ACCEPT_TRIP, CANCEL_TRIP, VoiceCommandManager, VoiceCommandState, ERROR, EXECUTING_ACTION (+4 more)

### Community 8 - "Driver Home Shift Actions"
Cohesion: 0.13
Nodes (3): HomeActivity, Runnable, RutaSimple

### Community 9 - "Backend Users and Login"
Cohesion: 0.12
Nodes (7): LoginSerializer, AuthMeView, crear_sesion_para_usuario(), DemoPasajeroLoginView, HealthCheckView, LoginView, RootView

### Community 10 - "Accessibility and Profile"
Cohesion: 0.13
Nodes (6): AccessibilityPreferences, TextScale, EXTRA_LARGE, LARGE, NORMAL, ProfileActivity

### Community 11 - "Incidents API"
Cohesion: 0.13
Nodes (6): Incidente, CalificacionSerializer, IncidenteSerializer, IncidenteDetailView, IncidenteListCreateView, registrar_incidente_panico()

### Community 13 - "Vehicles API"
Cohesion: 0.14
Nodes (7): ConductorUpdateSerializer, DocumentoSerializer, MovilSerializer, MovilDetailView, MovilListCreateView, normalizar_campos_conductor(), _parsear_fecha()

### Community 14 - "Transit Lines API"
Cohesion: 0.15
Nodes (5): Linea, LineaSerializer, ConductorSeleccionarLineaView, LineaDetailView, LineaListCreateView

### Community 15 - "Ride Requests Manager"
Cohesion: 0.26
Nodes (3): SolicitudesManager, TypeToken, SolicitudViaje

### Community 16 - "Mobile Login Screen"
Cohesion: 0.18
Nodes (3): LoginRequest, LoginActivity, DataSanitizer

### Community 17 - "Drivers and Vehicles Data"
Cohesion: 0.14
Nodes (4): Conductor, Movil, Command, ProtocoloInacapCRUDTestCase

### Community 18 - "Operations API and Permissions"
Cohesion: 0.15
Nodes (6): EsAdmin, EsConductor, EsPasajero, IsMongoAuthenticated, require_roles(), has_permission()

### Community 19 - "Driver Route Screen"
Cohesion: 0.15
Nodes (3): RouteActivity, Runnable, ParadaConductor

### Community 20 - "Finance API"
Cohesion: 0.18
Nodes (3): CuotaListView, PagoListView, PagoResumenView

### Community 21 - "Trips API"
Cohesion: 0.16
Nodes (4): Viaje, ViajeDetailView, ViajeFinalizarView, ViajeListCreateView

### Community 22 - "Django App Configs"
Cohesion: 0.12
Nodes (5): ConductoresConfig, FinanzasConfig, IncidentesConfig, OperacionConfig, UsuariosConfig

### Community 23 - "Messages and Shifts Data"
Cohesion: 0.16
Nodes (5): Asignacion, Mensaje, Turno, MensajeSerializer, MensajeCentralListCreateView

### Community 26 - "Drivers API"
Cohesion: 0.22
Nodes (4): ConductorSerializer, ConductorDetailView, ConductorListCreateView, enriquecer_conductor()

### Community 28 - "Panic Alerts API"
Cohesion: 0.18
Nodes (6): AlertaPanico, AlertaPanicoSerializer, TurnoSerializer, UbicacionSerializer, ViajeSerializer, AlertaPanicoCreateView

### Community 30 - "Android Launcher Icons"
Cohesion: 0.29
Nodes (10): Android launcher icon, rounded square (hdpi): default Android robot on green grid, Android launcher icon, round (hdpi): default Android robot on green grid, Android launcher icon, rounded square (mdpi): default Android robot on green grid, Android launcher icon, round (mdpi): default Android robot on green grid, Android launcher icon, rounded square (xhdpi): default Android robot on green grid, Android launcher icon, round (xhdpi): default Android robot on green grid, Android launcher icon, rounded square (xxhdpi): default Android robot on green grid, Android launcher icon, round (xxhdpi): default Android robot on green grid (+2 more)

### Community 32 - "Web Icon Sprite"
Cohesion: 0.29
Nodes (7): Bluesky icon symbol, Discord icon symbol, Documentation icon symbol, GitHub icon symbol, Social (person with star) icon symbol, SVG icon sprite sheet (social and documentation icons), X icon symbol

### Community 33 - "Web Lint Rules"
Cohesion: 0.33
Nodes (5): plugins, rules, react/only-export-components, react/rules-of-hooks, $schema

### Community 34 - "Driver Chat Screenshot"
Cohesion: 0.47
Nodes (6): Header accessibility button, Driver bottom navigation (Inicio, Ruta, Pagos, Central, Perfil), Driver app Central CONATACOCH chat screen, Chat channel selector (Central, fleet radio, individual driver), Driver to Central dispatch messaging, Quick road-report chips (heavy traffic, mechanical failure, route detour)

### Community 36 - "Finance Serializers"
Cohesion: 0.50
Nodes (3): CuotaSerializer, PagoSerializer, TarifaSerializer

### Community 38 - "Web Logos and Images"
Cohesion: 0.67
Nodes (3): Web favicon (purple lightning bolt with blurred gradients), Hero illustration: two isometric stacked layers with purple base, Vite logo (lightning bolt between parentheses)

## Knowledge Gaps
- **35 isolated node(s):** `NORMAL`, `LARGE`, `EXTRA_LARGE`, `INACTIVE`, `LISTENING_COMMAND` (+30 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 273 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **26 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SessionStore` connect `Mobile Session Storage` to `Driver Activity Screens`, `Passenger Vehicle List and Map`, `Driver Home Shift Actions`, `Accessibility and Profile`, `Ride Requests Manager`, `Mobile Login Screen`, `Driver Route Screen`, `Payments and Voice Feedback`, `Mobile Panic Button`?**
  _High betweenness centrality (0.072) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `SessionStore` (e.g. with `.actualizarEstado()` and `.obtenerPendientes()`) actually correct?**
  _`SessionStore` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NORMAL`, `LARGE`, `EXTRA_LARGE` to the rest of the system?**
  _35 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Driver Activity Screens` be split into smaller, more focused modules?**
  _Cohesion score 0.06424050632911392 - nodes in this community are weakly interconnected._
- **Why does `Usuario` connect `Users and Demo Login` to `Data Sanitizing and Tests`, `Demo Data Seeding`, `Backend Users and Login`, `Vehicles API`, `Drivers and Vehicles Data`, `Operations API and Permissions`, `Drivers API`, `Session Token Authentication`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Are the 11 inferred relationships involving `Usuario` (e.g. with `Command` and `Command`) actually correct?**
  _`Usuario` has 11 INFERRED edges - model-reasoned connections that need verification._
- **Should `Mobile API Client and Chat` be split into smaller, more focused modules?**
  _Cohesion score 0.05672926447574335 - nodes in this community are weakly interconnected._