"""Plantillas de rol y privilegios de pedidos. Solo ADMIN gestiona cuentas."""
import json
from comun import validar

ACCIONES = ("CREAR", "EDITAR_PENDIENTES", "EDITAR_OTROS", "AVANZAR", "CORREGIR", "ELIMINAR")
ROLES = {
    "ADMIN": ACCIONES,
    "SUPERVISOR": ACCIONES[:-1],
    "VENDEDOR": ("CREAR", "EDITAR_PENDIENTES"),
    "OPERADOR": ("CREAR", "AVANZAR"),
    "REPARTIDOR": ("AVANZAR",),
}


def normalizar(rol, elegidas):
    validar(isinstance(rol, str) and rol in ROLES, "Rol desconocido.")
    validar(isinstance(elegidas, list) and len(elegidas) <= len(ACCIONES) and
            all(isinstance(p, str) and p in ACCIONES for p in elegidas) and
            len(set(elegidas)) == len(elegidas), "Lista de permisos inválida.")
    validar("CORREGIR" not in elegidas or "AVANZAR" in elegidas, "Corregir estados requiere poder avanzarlos.")
    validar(rol != "ADMIN" or len(elegidas) == len(ACCIONES), "El administrador necesita todos los permisos.")
    return [p for p in ACCIONES if p in elegidas]


def efectivos(u):
    if u["permisos"] is None:
        return list(ROLES[u["rol"]])
    return normalizar(u["rol"], json.loads(u["permisos"]))


def ficha(u, actor):
    principal = u["google"] is None and u["correo"] == "admin@pro.test"
    return dict(id=str(u["id"]), nombre=u["nombre"], correo=u["correo"], google=u["google"] is not None,
                protegido=principal or u["id"] == actor, rol=u["rol"], permisos=efectivos(u), revision=u["revision"])


def autorizar_edicion(permisos, pedido, valores, estados):
    mismo = valores[:3] == (pedido["cliente"], pedido["producto"], pedido["precio"]) and valores[4] == pedido["direccion"]
    edicion = "EDITAR_PENDIENTES" if pedido["estado"] == "PENDIENTE" else "EDITAR_OTROS"
    validar(edicion in permisos or mismo, "Sin permiso para modificar estos datos.", 403)
    if pedido["estado"] == valores[3]:
        validar(edicion in permisos, "Sin permiso para editar este pedido.", 403)
        return
    salto = estados.index(valores[3]) - estados.index(pedido["estado"])
    validar("CORREGIR" in permisos or (salto == 1 and "AVANZAR" in permisos),
            "No tienes permiso para este cambio de estado.", 403)
