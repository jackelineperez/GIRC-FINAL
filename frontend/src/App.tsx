import { useCallback, useState } from 'react';
import { AuthSection } from './components/AuthSection';
import { CatalogoSection } from './components/CatalogoSection';
import { DashboardSection } from './components/DashboardSection';
import { FeedbackBanners } from './components/FeedbackBanners';
import { Navbar } from './components/Navbar';
import { PedidosSection } from './components/PedidosSection';
import { ReportesSection } from './components/ReportesSection';
import { StockAlertTray } from './components/StockAlertTray';
import { useAuthSession } from './hooks/useAuthSession';
import { useGircData } from './hooks/useGircData';
import './girc.css';

export function App() {
  const [mensajeExito, setMensajeExito] = useState<string | null>(null);
  const [mensajeError, setMensajeError] = useState<string | null>(null);

  const limpiarMensajes = useCallback(() => {
    setMensajeError(null);
    setMensajeExito(null);
  }, []);

  const {
    usuario,
    autenticando,
    esAdmin,
    puedeCrearProductos,
    puedeVerReportes,
    puedeComprar,
    iniciarSesion,
    crearCuenta,
    cerrarSesion,
  } = useAuthSession();

  const {
    productos,
    pedidos,
    cargando,
    alertasStock,
    cargarDatos,
    cerrarAlerta,
    cerrarTodasLasAlertas,
  } = useGircData({ usuarioId: usuario?.id, onError: setMensajeError });

  const handleCerrarSesion = useCallback(async () => {
    try {
      await cerrarSesion();
      setMensajeError(null);
      setMensajeExito('Sesión cerrada correctamente.');
    } catch {
      setMensajeError('No fue posible cerrar la sesión. Vuelve a intentarlo.');
    }
  }, [cerrarSesion]);

  return (
    <>
      <Navbar
        usuario={usuario}
        esAdmin={esAdmin}
        onCerrarSesion={handleCerrarSesion}
      />

      <StockAlertTray
        alertas={alertasStock}
        onCerrarAlerta={cerrarAlerta}
        onCerrarTodas={cerrarTodasLasAlertas}
      />

      <main className="container">
        <FeedbackBanners
          mensajeError={mensajeError}
          mensajeExito={mensajeExito}
          onCerrarError={() => setMensajeError(null)}
          onCerrarExito={() => setMensajeExito(null)}
        />

        <AuthSection
          usuario={usuario}
          autenticando={autenticando}
          onLogin={iniciarSesion}
          onRegistro={crearCuenta}
          onCerrarSesion={handleCerrarSesion}
          onExito={setMensajeExito}
          onError={setMensajeError}
          onLimpiarMensajes={limpiarMensajes}
        />

        {usuario && (
          <>
            <DashboardSection
              rol={usuario.rol}
              esAdmin={esAdmin}
              productos={productos}
              pedidos={pedidos}
              cargando={cargando}
              onActualizar={() => cargarDatos('Inventario actualizado manualmente')}
            />

            <CatalogoSection
              productos={productos}
              cargando={cargando}
              puedeCrearProductos={puedeCrearProductos}
              onRecargar={cargarDatos}
              onExito={setMensajeExito}
              onError={setMensajeError}
              onLimpiarMensajes={limpiarMensajes}
            />

            <PedidosSection
              key={usuario.id}
              usuario={usuario}
              puedeComprar={puedeComprar}
              productos={productos}
              cargando={cargando}
              onRecargar={cargarDatos}
              onExito={setMensajeExito}
              onError={setMensajeError}
              onLimpiarMensajes={limpiarMensajes}
            />

            <ReportesSection
              puedeVerReportes={puedeVerReportes}
              pedidos={pedidos}
              cargando={cargando}
              onRecargar={cargarDatos}
              onError={setMensajeError}
            />
          </>
        )}
      </main>
    </>
  );
}

export default App;
