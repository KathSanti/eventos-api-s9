// =====================================================================
//  Frontend de Eventos
//  1) Inicia sesión con Microsoft Entra ID (MSAL) y obtiene un token con el rol
//  2) Llama al BFF con ese token: el BFF reenvía a ms-compras y ms-resumenes
// =====================================================================

const cfg = window.CONFIG;
const $ = (id) => document.getElementById(id);

// ---------- 1. Login con Entra ID (MSAL) ----------

const msalApp = new msal.PublicClientApplication({
  auth: {
    clientId: cfg.clientId,
    authority: `https://login.microsoftonline.com/${cfg.tenantId}`,
    redirectUri: window.location.origin + window.location.pathname   // .../web/index.html
  },
  cache: { cacheLocation: "sessionStorage" }
});

const PEDIDO_TOKEN = { scopes: [cfg.scope] };

let cuenta = null;   // usuario que inició sesión
let roles = [];      // ["ADMIN"] o ["CLIENTE"], vienen en el claim "roles" del token

async function iniciar() {
  try {
    await msalApp.initialize();
    const vueltaDelLogin = await msalApp.handleRedirectPromise();   // al volver desde Microsoft
    cuenta = vueltaDelLogin?.account ?? msalApp.getAllAccounts()[0] ?? null;

    if (!cuenta) {
      mostrar("login");
      return;
    }
    msalApp.setActiveAccount(cuenta);
    roles = leerRoles(await obtenerToken());
    mostrar("app");
    await cargarTodo();
  } catch (e) {
    mostrar("login");
    $("errorLogin").textContent = "No se pudo iniciar sesión: " + e.message;
  }
}

// Token para el BFF. Si venció, MSAL lo renueva solo; si no puede, vuelve al login
async function obtenerToken() {
  try {
    const r = await msalApp.acquireTokenSilent({ ...PEDIDO_TOKEN, account: cuenta });
    return r.accessToken;
  } catch (e) {
    if (e instanceof msal.InteractionRequiredAuthError) {
      await msalApp.acquireTokenRedirect(PEDIDO_TOKEN);
    }
    throw e;
  }
}

// Lee el claim "roles" del token (la parte del medio del JWT, en base64)
function leerRoles(token) {
  const parte = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
  return JSON.parse(atob(parte)).roles ?? [];
}

$("btnEntrar").onclick = () => msalApp.loginRedirect(PEDIDO_TOKEN);
$("btnSalir").onclick = () => msalApp.logoutRedirect({ postLogoutRedirectUri: window.location.href.split("?")[0] });

// ---------- 2. Llamadas al BFF ----------

async function llamarBff(metodo, ruta, cuerpo) {
  const token = await obtenerToken();
  const headers = { Authorization: `Bearer ${token}` };
  if (cuerpo) headers["Content-Type"] = "application/json";

  const resp = await fetch(cfg.apiBase + ruta, {
    method: metodo,
    headers,
    body: cuerpo ? JSON.stringify(cuerpo) : undefined
  });

  if (!resp.ok) {
    // Los microservicios responden { status, error, mensaje }: mostramos el mensaje
    let mensaje = resp.statusText || "Error";
    try {
      const error = await resp.json();
      mensaje = error.mensaje || error.message || mensaje;
    } catch { /* la respuesta no era JSON */ }
    throw new Error(`${mensaje} (${resp.status})`);
  }
  return resp;
}

const bffJson = async (metodo, ruta, cuerpo) => (await llamarBff(metodo, ruta, cuerpo)).json();

// ---------- 3. Pantallas ----------

function mostrar(pantalla) {
  $("login").hidden = pantalla !== "login";
  $("app").hidden = pantalla !== "app";
  $("usuario").hidden = pantalla !== "app";
  if (pantalla !== "app") return;

  const esAdmin = roles.includes("ADMIN");
  const esCliente = roles.includes("CLIENTE");
  $("nombreUsuario").textContent = cuenta.name || cuenta.username;
  $("rolUsuario").textContent = esAdmin ? "Administrador" : esCliente ? "Cliente" : "Sin rol";
  document.querySelectorAll(".solo-admin").forEach((e) => (e.hidden = !esAdmin));
  document.querySelectorAll(".solo-cliente").forEach((e) => (e.hidden = !esCliente));
  $("tituloCompras").textContent = esAdmin ? "Todas las compras" : "Mis compras";

  // El nombre y el email del formulario se completan con los datos del login
  $("nombreCliente").value = cuenta.name || "";
  $("emailCliente").value = cuenta.username || "";

  if (!esAdmin && !esCliente) {
    avisar("Tu usuario no tiene un rol asignado en Entra ID (ADMIN o CLIENTE).", true);
  }
}

async function cargarTodo() {
  await Promise.all([cargarEventos(), cargarCompras()]);
  if (roles.includes("ADMIN")) await cargarEstadisticas();
}

// Eventos
let eventos = [];

async function cargarEventos() {
  try {
    eventos = await bffJson("GET", "/bff/eventos");
    mostrarTarjetasEventos();

    const select = $("selEvento");
    select.replaceChildren(...eventos.map((e) => {
      const opcion = document.createElement("option");
      opcion.value = e.nombre;
      opcion.textContent = `${e.nombre} · ${fecha(e.fecha)} · ${pesos(e.precio)}`;
      return opcion;
    }));
  } catch (e) {
    avisar("Eventos: " + e.message, true);
  }
}

// Tarjetas de eventos con imagen. Las 2 imágenes están en web/img/ y se alternan:
// son decorativas, el evento en la base de datos solo tiene nombre, fecha y precio
const IMAGENES = ["img/evento-1.svg", "img/evento-2.svg"];

function mostrarTarjetasEventos() {
  const grid = $("gridEventos");
  if (!eventos.length) {
    const vacio = document.createElement("p");
    vacio.className = "vacio";
    vacio.textContent = "No hay eventos disponibles";
    grid.replaceChildren(vacio);
    return;
  }
  grid.replaceChildren(...eventos.map((e, i) => {
    const tarjeta = document.createElement("article");
    tarjeta.className = "tarjeta-evento";

    const img = document.createElement("img");
    img.src = IMAGENES[i % IMAGENES.length];
    img.alt = "";

    const cuerpo = document.createElement("div");
    cuerpo.className = "cuerpo";
    const titulo = document.createElement("h3");
    titulo.textContent = e.nombre;
    const cuando = document.createElement("span");
    cuando.className = "fecha";
    cuando.textContent = "📅 " + fecha(e.fecha);
    const precio = document.createElement("span");
    precio.className = "precio";
    precio.textContent = pesos(e.precio);
    cuerpo.append(titulo, cuando, precio);

    // El cliente puede elegir el evento desde la tarjeta: queda seleccionado en el formulario de compra
    if (roles.includes("CLIENTE")) {
      cuerpo.append(boton("Comprar entradas", async () => {
        $("selEvento").value = e.nombre;
        $("formCompra").scrollIntoView({ behavior: "smooth", block: "center" });
        $("formCompra").cantidad.focus();
      }));
    }
    tarjeta.append(img, cuerpo);
    return tarjeta;
  }));
}

$("formEvento").onsubmit = (ev) => enviarFormulario(ev, async (datos) => {
  await bffJson("POST", "/bff/eventos", {
    nombre: datos.nombre,
    fecha: datos.fecha,
    precio: Number(datos.precio)
  });
  avisar(`Evento "${datos.nombre}" agregado`);
  ev.target.reset();
  await cargarEventos();
});

// Compras (PRODUCE: la compra se publica en la cola 1)
$("formCompra").onsubmit = (ev) => enviarFormulario(ev, async (datos) => {
  const compra = await bffJson("POST", "/bff/compras", {
    nombreCliente: datos.nombreCliente,
    emailCliente: datos.emailCliente,
    nombreEvento: datos.nombreEvento,
    cantidad: Number(datos.cantidad)
  });
  mostrarResumen(compra);
  avisar(`Compra N° ${compra.numeroResumen} realizada: el ticket se publicó en la cola 1`);
  await cargarCompras();
});

function mostrarResumen(c) {
  $("resumenTitulo").textContent = `Resumen de tu compra N° ${c.numeroResumen}`;
  $("rEvento").textContent = c.nombreEvento;
  $("rFecha").textContent = fecha(c.fechaEvento);
  $("rCantidad").textContent = c.cantidad;
  $("rUnitario").textContent = pesos(c.precioUnitario);
  $("rTotal").textContent = pesos(c.precioTotal);
  $("resumen").hidden = false;
}

async function cargarCompras() {
  try {
    const compras = await bffJson("GET", "/bff/compras");
    llenarTabla("tablaCompras", compras, (c) => [
      c.numeroResumen,
      c.nombreEvento + (c.activa === false ? " (desactivada)" : ""),
      fecha(c.fechaEvento),
      celdaNumero(c.cantidad),
      celdaNumero(pesos(c.precioTotal)),
      fechaHora(c.fechaCompra),
      botonesS3(c.numeroResumen)
    ], "Todavía no hay compras");
  } catch (e) {
    avisar("Compras: " + e.message, true);
  }
}

// Resumen en S3 (ms-resumenes). Requiere que la cola ya se haya procesado
function botonesS3(numero) {
  const subir = boton("Subir", async () => {
    await bffJson("POST", `/bff/resumenes/${numero}/s3`);
    avisar(`Resumen N° ${numero} guardado en S3`);
  });
  const descargar = boton("Descargar", async () => {
    const resp = await llamarBff("GET", `/bff/resumenes/${numero}/s3`);
    descargarArchivo(await resp.blob(), `resumen-compra-${numero}.txt`);
  }, true);
  const div = document.createElement("div");
  div.className = "acciones";
  div.append(subir, descargar);
  return div;
}

// Panel ADMIN (CONSUME: saca los tickets de la cola 1)
$("btnProcesar").onclick = () => ejecutar($("btnProcesar"), async () => {
  const r = await bffJson("POST", "/bff/procesar");
  $("resultadoProcesar").textContent =
    `Se guardaron ${r.ticketsGuardados} ticket(s) desde la cola 1 en la tabla "ticket".`;
  avisar("Cola 1 procesada");
});

$("btnEstadisticas").onclick = () => ejecutar($("btnEstadisticas"), cargarEstadisticas);

async function cargarEstadisticas() {
  try {
    const stats = await bffJson("GET", "/bff/estadisticas");
    llenarTabla("tablaEstadisticas", stats, (s) => [
      s.evento,
      celdaNumero(s.totalCompras),
      celdaNumero(s.entradasVendidas),
      celdaNumero(pesos(s.ingresosTotales))
    ], "Sin ventas todavía");
  } catch (e) {
    avisar("Estadísticas: " + e.message, true);
  }
}

// ---------- 4. Ayudantes ----------

// Llena una tabla. textContent (no innerHTML) para que ningún dato se interprete como HTML
function llenarTabla(idTbody, filas, columnas, textoVacio) {
  const tbody = $(idTbody);
  if (!filas.length) {
    const td = document.createElement("td");
    td.colSpan = 10;
    td.className = "vacio";
    td.textContent = textoVacio;
    tbody.replaceChildren(fila([td]));
    return;
  }
  tbody.replaceChildren(...filas.map((f) => fila(columnas(f).map(celda))));
}

function fila(celdas) {
  const tr = document.createElement("tr");
  tr.append(...celdas);
  return tr;
}

function celda(valor) {
  if (valor instanceof HTMLTableCellElement) return valor;
  const td = document.createElement("td");
  if (valor instanceof Node) td.append(valor);
  else td.textContent = valor ?? "";
  return td;
}

function celdaNumero(valor) {
  const td = celda(valor);
  td.className = "numero";
  return td;
}

function boton(texto, accion, secundario = false) {
  const b = document.createElement("button");
  b.textContent = texto;
  b.className = "chico" + (secundario ? " secundario" : "");
  b.onclick = () => ejecutar(b, accion);
  return b;
}

// Ejecuta una acción mostrando el error si falla, y deshabilita el botón mientras tanto
async function ejecutar(btn, accion) {
  btn.disabled = true;
  try {
    await accion();
  } catch (e) {
    avisar(e.message, true);
  } finally {
    btn.disabled = false;
  }
}

function enviarFormulario(ev, accion) {
  ev.preventDefault();
  const datos = Object.fromEntries(new FormData(ev.target));
  return ejecutar(ev.target.querySelector("button[type=submit]"), () => accion(datos));
}

function descargarArchivo(blob, nombre) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = nombre;
  document.body.append(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

let temporizadorAviso;
function avisar(mensaje, esError = false) {
  const aviso = $("aviso");
  aviso.textContent = mensaje;
  aviso.className = esError ? "error" : "ok";
  aviso.hidden = false;
  clearTimeout(temporizadorAviso);
  temporizadorAviso = setTimeout(() => (aviso.hidden = true), 6000);
}

const formatoPesos = new Intl.NumberFormat("es-CL", { style: "currency", currency: "CLP" });
const pesos = (n) => formatoPesos.format(Number(n));

// "2027-03-20" -> "20-03-2027"
const fecha = (iso) => (iso ? iso.slice(0, 10).split("-").reverse().join("-") : "");
// "2026-12-16T10:30:00" -> "16-12-2026 10:30"
const fechaHora = (iso) => (iso ? `${fecha(iso)} ${iso.slice(11, 16)}` : "");

iniciar();
