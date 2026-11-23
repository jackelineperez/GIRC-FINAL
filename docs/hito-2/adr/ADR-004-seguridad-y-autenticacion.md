# ADR-004: Autenticación y autorización de operadores

- **Estado:** Aceptada
- **Fecha:** 2026-11-22

## Contexto y problema

Las acciones de catálogo y pedidos requieren control de permisos en la API. El propietario de un pedido debe derivarse de la identidad autenticada.

## Alternativas evaluadas

1. Spring Security stateless con JWT/OIDC.
2. Sesión web con cookie segura.
3. Mantener API pública, solo para demo local sin datos sensibles.

## Decisión tomada

Spring Security mantiene una sesión HTTP con cookie HttpOnly, SameSite=Lax y protección CSRF. El login verifica el hash BCrypt y rota el identificador de sesión. El registro asigna `USUARIO`; `ADMINISTRADOR` puede crear productos y listar todos los pedidos. Los usuarios normales consultan sus propios pedidos. El ID se obtiene del principal. React accede por el proxy del mismo origen.

## Consecuencias y trade-offs

- **Beneficio:** permisos comprobados en la API, cierre que invalida la sesión y ausencia de credenciales de demostración en SQL. El perfil `dev` admite un administrador con contraseña suministrada.
- **Coste:** el servidor mantiene la sesión en memoria. Un cambio de rol requiere volver a iniciar sesión. El despliegue distribuido requiere coordinar sesiones.
- **Verificación:** la integración cubre 401, 403, CSRF, asignación del rol, separación de pedidos y cierre de sesión. Para producción quedan TLS y límites de intentos de acceso.
