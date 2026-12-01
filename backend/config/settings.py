"""
Configuración de Django para el proyecto Colectivos (CONATACOCH).
Persistencia NoSQL vía MongoEngine en MongoDB.
"""
import os
import sys
from pathlib import Path
from dotenv import load_dotenv
import mongoengine

BASE_DIR = Path(__file__).resolve().parent.parent

# Cargar variables de entorno desde .env
load_dotenv(BASE_DIR / '.env')

# Asegurar que apps y BASE_DIR estén en sys.path
if str(BASE_DIR) not in sys.path:
    sys.path.insert(0, str(BASE_DIR))

SECRET_KEY = os.getenv('SECRET_KEY', 'django-insecure-colectivos-conatacoch-chile-2026')
DEBUG = os.getenv('DEBUG', 'True').lower() in ('true', '1', 'yes')

ALLOWED_HOSTS = [
    h.strip() for h in os.getenv('ALLOWED_HOSTS', 'localhost,127.0.0.1,10.0.2.2,10.0.2.15,*').split(',') if h.strip()
]

# Sin ORM relacional: persistencia exclusiva con MongoEngine
DATABASES = {}

INSTALLED_APPS = [
    'django.contrib.staticfiles',
    'corsheaders',
    'rest_framework',
    'apps.common',
    'apps.usuarios',
    'apps.conductores',
    'apps.operacion',
    'apps.finanzas',
    'apps.incidentes',
]

MIDDLEWARE = [
    'corsheaders.middleware.CorsMiddleware',
    'django.middleware.common.CommonMiddleware',
]

ROOT_URLCONF = 'config.urls'

TEMPLATES = []

WSGI_APPLICATION = 'config.wsgi.application'
ASGI_APPLICATION = 'config.asgi.application'

# Configuración Regional
LANGUAGE_CODE = 'es-cl'
TIME_ZONE = 'America/Santiago'
USE_I18N = True
USE_TZ = True

# Archivos estáticos
STATIC_URL = 'static/'

# CORS - permitir desarrollo frontend (Vite / React en 5173 u otros)
CORS_ALLOW_ALL_ORIGINS = True
CORS_ALLOW_CREDENTIALS = True

# Django REST Framework
REST_FRAMEWORK = {
    'DEFAULT_AUTHENTICATION_CLASSES': [
        'apps.usuarios.authentication.MongoTokenAuthentication',
    ],
    'DEFAULT_PERMISSION_CLASSES': [
        'rest_framework.permissions.AllowAny',
    ],
    'UNAUTHENTICATED_USER': None,
    'DEFAULT_RENDERER_CLASSES': [
        'rest_framework.renderers.JSONRenderer',
    ],
}

# Correo saliente (envío de reportes). Sin usuario y clave, el envío queda deshabilitado.
EMAIL_BACKEND = 'django.core.mail.backends.smtp.EmailBackend'
EMAIL_HOST = os.getenv('EMAIL_HOST', 'smtp.gmail.com')
EMAIL_PORT = int(os.getenv('EMAIL_PORT', '587'))
EMAIL_USE_TLS = os.getenv('EMAIL_USE_TLS', 'True').lower() in ('true', '1', 'yes')
EMAIL_HOST_USER = os.getenv('EMAIL_HOST_USER', '')
# Google muestra las contraseñas de aplicación en grupos separados por espacios
EMAIL_HOST_PASSWORD = ''.join(os.getenv('EMAIL_HOST_PASSWORD', '').split())
EMAIL_TIMEOUT = 15
DEFAULT_FROM_EMAIL = EMAIL_HOST_USER or 'reportes@localhost'

# Conexión MongoDB vía MongoEngine
MONGODB_URI = os.getenv('MONGODB_URI', 'mongodb://127.0.0.1:27017/colectivos')
MONGODB_NAME = os.getenv('MONGODB_NAME', 'colectivos')

try:
    mongoengine.connect(
        db=MONGODB_NAME,
        host=MONGODB_URI,
        alias='default',
        serverSelectionTimeoutMS=1000,
        connectTimeoutMS=1000,
        socketTimeoutMS=2000,
    )
except Exception as exc:
    print(f"[MongoDB] Advertencia al conectar: {exc}")
