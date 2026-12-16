// =====================================================================
//  Configuración del frontend (no son secretos: son datos públicos de la app)
// =====================================================================
window.CONFIG = {
  // Microsoft Entra ID: ID del directorio (tenant) y de la aplicación (client ID)
  tenantId: "304e2867-4a2d-4e20-a0ca-09ad18f5dfb2",
  clientId: "f3e74357-a902-4c3e-bd0b-d11d7e4c24d4",

  // Permiso que se pide al iniciar sesión (Entra ID -> Exponer una API)
  scope: "api://f3e74357-a902-4c3e-bd0b-d11d7e4c24d4/datos.leer",

  // Dirección del BFF. Vacío = el mismo dominio: el frontend y el BFF entran por el mismo API Gateway
  apiBase: ""
};
