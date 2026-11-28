from rest_framework import serializers


class IncidenteSerializer(serializers.Serializer):
    id = serializers.CharField(read_only=True)
    tipo = serializers.CharField(max_length=50, required=True)
    descripcion = serializers.CharField(required=True)
    usuario_id = serializers.CharField(required=False, allow_blank=True, default='')
    origen = serializers.CharField(required=False, allow_blank=True, default='')
    sector = serializers.CharField(required=False, allow_blank=True, default='')
    ubicacion = serializers.DictField(required=False, default=dict)
    viaje_id = serializers.CharField(required=False, allow_null=True, allow_blank=True)
    estado = serializers.ChoiceField(
        choices=['ACTIVA', 'PENDIENTE', 'EN_REVISION', 'RESUELTO'],
        default='ACTIVA',
        required=False
    )
    creado_en = serializers.DateTimeField(read_only=True)


class CalificacionSerializer(serializers.Serializer):
    id = serializers.CharField(read_only=True)
    viaje_id = serializers.CharField(required=True)
    pasajero_id = serializers.CharField(required=True)
    conductor_id = serializers.CharField(required=True)
    puntaje = serializers.IntegerField(min_value=1, max_value=5, required=True)
    comentario = serializers.CharField(required=False, allow_blank=True, default='')
