from django.urls import re_path
from apps.incidentes.views import IncidenteListCreateView, IncidenteDetailView

urlpatterns = [
    re_path(r'^/?$', IncidenteListCreateView.as_view(), name='incidentes-list-create'),
    re_path(r'^(?P<pk>[^/]+)/?$', IncidenteDetailView.as_view(), name='incidentes-detail'),
]
