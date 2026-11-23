import { useCallback, useEffect, useState } from 'react';
import { consultarSesion, loginUsuario, logoutUsuario, registrarUsuario } from '../services/gircApi';
import { LoginRequest, RegistroUsuarioRequest, UsuarioSesion } from '../types/girc';
import { normalizarRol } from '../utils/formatters';

export function useAuthSession() {
  const [usuario, setUsuario] = useState<UsuarioSesion | null>(null);
  const [autenticando, setAutenticando] = useState(true);

  useEffect(() => {
    let vigente = true;
    void consultarSesion().then(
      (sesion) => { if (vigente) setUsuario(sesion); },
      () => { if (vigente) setUsuario(null); },
    ).finally(() => { if (vigente) setAutenticando(false); });
    return () => { vigente = false; };
  }, []);

  const rolActivo = normalizarRol(usuario?.rol);
  const esAdmin = rolActivo === 'ADMINISTRADOR';
  const puedeCrearProductos = esAdmin;
  const puedeVerReportes = esAdmin;
  const puedeComprar = usuario !== null;

  const iniciarSesion = useCallback(async (payload: LoginRequest): Promise<UsuarioSesion> => {
    setAutenticando(true);
    try {
      const sesion = await loginUsuario(payload);
      setUsuario(sesion);
      return sesion;
    } finally {
      setAutenticando(false);
    }
  }, []);

  const crearCuenta = useCallback(async (payload: RegistroUsuarioRequest): Promise<UsuarioSesion> => {
    setAutenticando(true);
    try {
      return await registrarUsuario(payload);
    } finally {
      setAutenticando(false);
    }
  }, []);

  const cerrarSesion = useCallback(async () => {
    await logoutUsuario();
    setUsuario(null);
  }, []);

  return {
    usuario,
    autenticando,
    esAdmin,
    puedeCrearProductos,
    puedeVerReportes,
    puedeComprar,
    iniciarSesion,
    crearCuenta,
    cerrarSesion,
  };
}
