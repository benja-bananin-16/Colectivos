"""
Envío por correo de los reportes PDF que genera el panel.
Requiere las variables EMAIL_* en backend/.env (ver .env.example).
"""
import base64
import binascii
import logging
import re

from django.conf import settings
from django.core.exceptions import ValidationError
from django.core.mail import EmailMessage
from django.core.validators import validate_email
from rest_framework import status
from rest_framework.response import Response
from rest_framework.views import APIView

from apps.usuarios.permissions import EsAdmin

MAX_ADJUNTOS = 2
MAX_BYTES = 1_000_000
RE_NOMBRE_PDF = re.compile(r'^[A-Za-z0-9_-]{1,80}\.pdf$')


def correo_configurado() -> bool:
    return bool(settings.EMAIL_HOST_USER and settings.EMAIL_HOST_PASSWORD)


def leer_adjuntos(datos):
    """Valida los archivos recibidos y retorna [(nombre, bytes)]. Lanza ValueError."""
    if not isinstance(datos, list) or not 1 <= len(datos) <= MAX_ADJUNTOS:
        raise ValueError('Debe adjuntar uno o dos reportes.')
    adjuntos = []
    for item in datos:
        if not isinstance(item, dict):
            raise ValueError('Adjunto inválido.')
        nombre = str(item.get('nombre', ''))
        if not RE_NOMBRE_PDF.match(nombre):
            raise ValueError('Nombre de archivo inválido.')
        try:
            contenido = base64.b64decode(str(item.get('contenido', '')), validate=True)
        except (binascii.Error, ValueError):
            raise ValueError('El archivo adjunto está dañado.')
        if not contenido.startswith(b'%PDF-') or len(contenido) > MAX_BYTES:
            raise ValueError('Solo se pueden enviar archivos PDF de hasta 1 MB.')
        adjuntos.append((nombre, contenido))
    return adjuntos


class CorreoReportesView(APIView):
    """
    GET  /api/reportes/correo  -> indica si el servidor puede enviar correos.
    POST /api/reportes/correo  -> {"destinatario": "...", "adjuntos": [{"nombre", "contenido" (base64)}]}
    """
    permission_classes = [EsAdmin]

    def get(self, request):
        return Response({'configurado': correo_configurado()})

    def post(self, request):
        destinatario = str(request.data.get('destinatario', '')).strip()
        try:
            validate_email(destinatario)
        except ValidationError:
            return Response({'error': 'Correo de destino inválido.'}, status=status.HTTP_400_BAD_REQUEST)
        try:
            adjuntos = leer_adjuntos(request.data.get('adjuntos'))
        except ValueError as exc:
            return Response({'error': str(exc)}, status=status.HTTP_400_BAD_REQUEST)
        if not correo_configurado():
            return Response(
                {'error': 'El servidor no tiene configurado el correo.'},
                status=status.HTTP_503_SERVICE_UNAVAILABLE
            )

        mensaje = EmailMessage(
            subject='CONATACOCH: reportes de vigencia',
            body='Se adjuntan los reportes de vigencia emitidos desde el panel de CONATACOCH.',
            from_email=settings.DEFAULT_FROM_EMAIL,
            to=[destinatario],
        )
        for nombre, contenido in adjuntos:
            mensaje.attach(nombre, contenido, 'application/pdf')
        try:
            mensaje.send()
        except Exception:
            logging.getLogger(__name__).exception('No se pudo enviar el correo de reportes')
            return Response(
                {'error': 'El servidor de correo rechazó el envío. Revise la configuración.'},
                status=status.HTTP_502_BAD_GATEWAY
            )
        return Response({'enviado': True})
