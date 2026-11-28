# Graph Report - Colectivos  (2026-11-24)

## Corpus Check
- Large corpus: 123 files · ~1,456,051 words. Semantic extraction will be expensive (many Claude tokens). Consider running on a subfolder.

## Summary
- 893 nodes · 2014 edges · 52 communities (26 shown, 26 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 103 edges (avg confidence: 0.92)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13
- Community 14
- Community 15
- Community 16
- Community 17
- Community 18
- Community 19
- Community 20
- Community 22
- Community 23
- Community 24
- Community 25
- Community 26
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33

## God Nodes (most connected - your core abstractions)
1. `SessionStore` - 49 edges
2. `Usuario` - 32 edges
3. `HomeActivity` - 30 edges
4. `Conductor` - 28 edges
5. `Movil` - 26 edges
6. `CentralChatActivity` - 22 edges
7. `Linea` - 21 edges
8. `RouteActivity` - 21 edges
9. `VoiceCommandManager` - 20 edges
10. `ListaColectivosActivity` - 20 edges

## Surprising Connections (you probably didn't know these)
- `backend/ API REST y Base de Datos` --references--> `Colectivos Backend`  [INFERRED]
  README.md → backend/README.md
- `React + Vite template` --conceptually_related_to--> `luis/ Panel Web de Administracion`  [INFERRED]
  luis/README.md → README.md
- `API Endpoints principales` --implements--> `Boton de alerta/panico`  [INFERRED]
  backend/README.md → README.md
- `Command` --uses--> `Linea`  [INFERRED]
  backend/apps/common/management/commands/sanitizar_db.py → backend/apps/conductores/documents.py
- `Command` --uses--> `Movil`  [INFERRED]
  backend/apps/common/management/commands/sanitizar_db.py → backend/apps/conductores/documents.py

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Backend stack** — backend_readme_django, backend_readme_mongodb, backend_readme_token_auth [EXTRACTED 1.00]
- **CONATACOCH three-module system** — readme_backend, readme_movil, readme_luis [EXTRACTED 1.00]

## Communities (52 total, 26 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.07
Nodes (3): CentralChatActivity, ApiClient, TypeToken

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (18): MensajesAdapter, MensajeViewHolder, ActualizarEstadoViajeRequest, ApiService, AuthResponse, ConductorResponse, FallbackHostInterceptor, MensajeRequest (+10 more)

### Community 2 - "Community 2"
Cohesion: 0.06
Nodes (53): index.html entry page (luisg_frontadmin), dependencies, lucide-react@^1.52.0, react@^19.2.8, react-dom@^19.2.8, recharts@^3.10.1, devDependencies, oxlint@^1.81.0 (+45 more)

### Community 3 - "Community 3"
Cohesion: 0.06
Nodes (9): Colectivo, ColectivoRepository, ColectivoAdapter, ColectivoViewHolder, ListaColectivosActivity, TextWatcher, ParaderoConcurrente, LocationListener (+1 more)

### Community 4 - "Community 4"
Cohesion: 0.07
Nodes (8): AccessibilityPreferences, TextScale, EXTRA_LARGE, LARGE, NORMAL, VoiceFeedback, PaymentsActivity, ProfileActivity

### Community 5 - "Community 5"
Cohesion: 0.10
Nodes (7): Documento, Linea, Command, Cuota, Pago, Tarifa, Command

### Community 6 - "Community 6"
Cohesion: 0.09
Nodes (12): VoiceAction, ACCEPT_PASSENGERS, ACCEPT_TRIP, CANCEL_TRIP, VoiceCommandManager, VoiceCommandState, ERROR, EXECUTING_ACTION (+4 more)

### Community 7 - "Community 7"
Cohesion: 0.10
Nodes (11): Command, limpiar_patente(), limpiar_rut(), sanitizar_nombre(), sanitizar_rut(), sanitizar_telefono(), validar_formato_rut(), LoginSerializer (+3 more)

### Community 8 - "Community 8"
Cohesion: 0.12
Nodes (7): CalificacionSerializer, registrar_incidente_panico(), IsMongoAuthenticated, AuthMeView, DemoPasajeroLoginView, HealthCheckView, RootView

### Community 9 - "Community 9"
Cohesion: 0.09
Nodes (5): MongoTokenAuthentication, Sesion, Usuario, crear_sesion_para_usuario(), DemoConductorLoginView

### Community 10 - "Community 10"
Cohesion: 0.10
Nodes (10): AlertaPanico, Asignacion, Mensaje, Turno, AlertaPanicoSerializer, MensajeSerializer, TurnoSerializer, UbicacionSerializer (+2 more)

### Community 11 - "Community 11"
Cohesion: 0.09
Nodes (28): Django apps: usuarios, conductores, operacion, finanzas, incidentes, Colectivos Backend, Django 5 + Django REST Framework, API Endpoints principales, MongoDB (colectivos) via MongoEngine, Puerto 8010, Seed de datos iniciales, Token auth (coleccion sesiones) (+20 more)

### Community 12 - "Community 12"
Cohesion: 0.13
Nodes (6): UbicacionEmbedded, Viaje, ViajeSerializer, ViajeDetailView, ViajeFinalizarView, ViajeListCreateView

### Community 13 - "Community 13"
Cohesion: 0.13
Nodes (5): Conductor, Movil, Command, ProtocoloInacapCRUDTestCase, ConductorSeleccionarLineaView

### Community 14 - "Community 14"
Cohesion: 0.17
Nodes (3): LoginRequest, LoginActivity, DataSanitizer

### Community 15 - "Community 15"
Cohesion: 0.16
Nodes (7): sanitizar_patente(), validar_patente(), ConductorSerializer, ConductorUpdateSerializer, DocumentoSerializer, MovilSerializer, MovilListCreateView

### Community 16 - "Community 16"
Cohesion: 0.11
Nodes (5): Calificacion, Incidente, IncidenteSerializer, IncidenteDetailView, IncidenteListCreateView

### Community 17 - "Community 17"
Cohesion: 0.16
Nodes (3): RouteActivity, Runnable, ParadaConductor

### Community 18 - "Community 18"
Cohesion: 0.15
Nodes (3): CuotaListView, PagoListView, PagoResumenView

### Community 19 - "Community 19"
Cohesion: 0.12
Nodes (5): ConductoresConfig, FinanzasConfig, IncidentesConfig, OperacionConfig, UsuariosConfig

### Community 22 - "Community 22"
Cohesion: 0.17
Nodes (3): HomeActivity, Runnable, RutaSimple

### Community 24 - "Community 24"
Cohesion: 0.15
Nodes (5): EsAdmin, EsConductor, EsPasajero, require_roles(), has_permission()

### Community 26 - "Community 26"
Cohesion: 0.22
Nodes (3): ConductorDetailView, ConductorListCreateView, enriquecer_conductor()

### Community 27 - "Community 27"
Cohesion: 0.26
Nodes (3): LineaSerializer, LineaDetailView, LineaListCreateView

### Community 31 - "Community 31"
Cohesion: 0.33
Nodes (5): plugins, rules, react/only-export-components, react/rules-of-hooks, $schema

### Community 32 - "Community 32"
Cohesion: 0.50
Nodes (3): CuotaSerializer, PagoSerializer, TarifaSerializer

## Knowledge Gaps
- **24 isolated node(s):** `NORMAL`, `LARGE`, `EXTRA_LARGE`, `INACTIVE`, `LISTENING_COMMAND` (+19 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 261 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **26 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `SessionStore` connect `Community 23` to `Community 0`, `Community 3`, `Community 4`, `Community 14`, `Community 17`, `Community 21`, `Community 22`, `Community 25`, `Community 28`?**
  _High betweenness centrality (0.080) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `SessionStore` (e.g. with `.actualizarEstado()` and `.obtenerPendientes()`) actually correct?**
  _`SessionStore` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NORMAL`, `LARGE`, `EXTRA_LARGE` to the rest of the system?**
  _24 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.06593406593406594 - nodes in this community are weakly interconnected._
- **Why does `Usuario` connect `Community 9` to `Community 5`, `Community 7`, `Community 8`, `Community 13`, `Community 15`, `Community 24`, `Community 26`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Are the 11 inferred relationships involving `Usuario` (e.g. with `Command` and `Command`) actually correct?**
  _`Usuario` has 11 INFERRED edges - model-reasoned connections that need verification._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.0579476861167002 - nodes in this community are weakly interconnected._