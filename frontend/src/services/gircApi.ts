import {
  CrearPedidoRequest,
  CrearProductoRequest,
  LoginRequest,
  PedidoResponse,
  Producto,
  RegistroUsuarioRequest,
  UsuarioSesion,
} from '../types/girc';

export type {
  CrearPedidoRequest,
  CrearProductoRequest,
  LoginRequest,
  PedidoResponse,
  Producto,
  RegistroUsuarioRequest,
  RolUsuario,
  UsuarioSesion,
} from '../types/girc';

interface ErrorResponse {
  status?: number;
  error?: string;
  message?: string;
}

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    message: string,
    public readonly errorCode?: string,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

const API_BASE = '/api/v1';

async function readError(response: Response, fallback: string): Promise<ApiError> {
  const body = await response.json().catch(() => null) as ErrorResponse | null;
  return new ApiError(response.status, body?.message ?? fallback, body?.error);
}

async function post(path: string, fallback: string, payload?: object): Promise<Response> {
  const csrfResponse = await fetch(`${API_BASE}/auth/csrf`, { cache: 'no-store' });
  if (!csrfResponse.ok) throw await readError(csrfResponse, 'No fue posible preparar la solicitud.');
  const csrf = await csrfResponse.json() as { headerName: string; token: string };
  const response = await fetch(`${API_BASE}${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: payload === undefined ? undefined : JSON.stringify(payload),
  });
  if (!response.ok) throw await readError(response, fallback);
  return response;
}

export async function loginUsuario(payload: LoginRequest): Promise<UsuarioSesion> {
  const response = await post('/auth/login', 'No fue posible iniciar sesión.', payload);
  return response.json() as Promise<UsuarioSesion>;
}

export async function registrarUsuario(payload: RegistroUsuarioRequest): Promise<UsuarioSesion> {
  const response = await post('/auth/registro', 'No fue posible registrar el usuario.', payload);
  return response.json() as Promise<UsuarioSesion>;
}

export async function consultarSesion(): Promise<UsuarioSesion | null> {
  const response = await fetch(`${API_BASE}/auth/sesion`, { cache: 'no-store' });
  if (response.status === 401) return null;
  if (!response.ok) throw await readError(response, 'No fue posible consultar la sesión.');
  return response.json() as Promise<UsuarioSesion>;
}

export async function logoutUsuario(): Promise<void> {
  await post('/auth/logout', 'No fue posible cerrar la sesión.');
}

export async function listarProductos(): Promise<Producto[]> {
  const response = await fetch(`${API_BASE}/productos`);
  if (!response.ok) throw await readError(response, 'No fue posible cargar el inventario.');
  return response.json() as Promise<Producto[]>;
}

export async function crearProducto(payload: CrearProductoRequest): Promise<Producto> {
  const response = await post('/productos', 'No fue posible registrar el producto.', payload);
  return response.json() as Promise<Producto>;
}

export async function listarPedidos(): Promise<PedidoResponse[]> {
  const response = await fetch(`${API_BASE}/pedidos`);
  if (!response.ok) throw await readError(response, 'No fue posible cargar los pedidos.');
  return response.json() as Promise<PedidoResponse[]>;
}

export async function crearPedido(payload: CrearPedidoRequest): Promise<PedidoResponse> {
  const response = await post('/pedidos', 'No fue posible registrar el pedido.', payload);
  return response.json() as Promise<PedidoResponse>;
}
