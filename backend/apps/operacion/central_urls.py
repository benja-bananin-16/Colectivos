from django.urls import path
from apps.operacion.views import MensajeCentralListCreateView

urlpatterns = [
    path('mensajes/', MensajeCentralListCreateView.as_view(), name='central-mensajes'),
]
