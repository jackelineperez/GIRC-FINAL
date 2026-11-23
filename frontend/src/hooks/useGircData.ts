import { useCallback, useEffect, useRef, useState } from 'react';
import { listarPedidos, listarProductos } from '../services/gircApi';
import { PedidoResponse, Producto, StockAlertItem } from '../types/girc';
import { construirAlertasDeProductos } from '../utils/formatters';

interface UseGircDataOptions {
  usuarioId: number | undefined;
  onError: (mensaje: string) => void;
}

export function useGircData({ usuarioId, onError }: UseGircDataOptions) {
  const [productos, setProductos] = useState<Producto[]>([]);
  const [pedidos, setPedidos] = useState<PedidoResponse[]>([]);
  const [cargando, setCargando] = useState(false);
  const [alertasStock, setAlertasStock] = useState<StockAlertItem[]>([]);
  const solicitudActual = useRef(0);

  const cargarDatos = useCallback(async (motivoAlertas = 'Detectado al consultar inventario en MariaDB') => {
    if (usuarioId === undefined) return;
    const solicitud = ++solicitudActual.current;
    setCargando(true);
    try {
      const [listaProductos, listaPedidos] = await Promise.all([
        listarProductos(),
        listarPedidos(),
      ]);
      if (solicitud !== solicitudActual.current) return;
      setProductos(listaProductos);
      setPedidos(listaPedidos);
      setAlertasStock(construirAlertasDeProductos(listaProductos, motivoAlertas));
    } catch (err) {
      if (solicitud !== solicitudActual.current) return;
      onError(
        err instanceof Error ? err.message : 'No fue posible conectar con el servidor backend.',
      );
    } finally {
      if (solicitud === solicitudActual.current) setCargando(false);
    }
  }, [onError, usuarioId]);

  useEffect(() => {
    setProductos([]);
    setPedidos([]);
    setAlertasStock([]);
    setCargando(false);
    void cargarDatos('Detectado al cargar el inventario');
    return () => { solicitudActual.current += 1; };
  }, [cargarDatos]);

  const cerrarAlerta = useCallback((alertaId: string) => {
    setAlertasStock((prev) => prev.filter((item) => item.id !== alertaId));
  }, []);

  const cerrarTodasLasAlertas = useCallback(() => {
    setAlertasStock([]);
  }, []);

  return {
    productos,
    pedidos,
    cargando,
    alertasStock,
    cargarDatos,
    cerrarAlerta,
    cerrarTodasLasAlertas,
  };
}
