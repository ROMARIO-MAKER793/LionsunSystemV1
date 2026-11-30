package com.lionsun.integration;

import com.lionsun.testsupport.ServidorPreproduccion;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;
import static com.lionsun.testsupport.ServidorPreproduccion.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration") @Isolated("Un SQL efímero por vez") @TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PreproduccionCarteraIT {
    private ServidorPreproduccion s;
    @BeforeAll void iniciar() throws Exception { s=new ServidorPreproduccion(); }
    @AfterAll void cerrar() { if(s!=null)s.close(); }

    @Test void guiasDeUnoDosYTresAniosMantienenIdentidadSaldoYReportes() throws Exception {
        int cliente=s.cliente("FICTICIO fechas antiguas", "");
        for(int anios=1;anios<=3;anios++) {
            var fecha=DIA.minusYears(anios); var numero=s.numero();
            var datos=s.datosGuia(cliente,numero,fecha,"100.01");
            var alta=s.post("/api/guias",datos); int id=alta.get("guia").get("id").asInt();
            var g=s.get("/api/guias/"+id);
            assertTrue(numero.matches("0[0-9]{5}")); assertEquals(numero,g.get("numeroGuia").asString());
            assertEquals(cliente,g.get("clienteId").asInt()); assertEquals(fecha.toString(),g.get("fechaEntrega").asString());
            assertEquals("NUEVA",g.get("origen").asString()); monto("100.01",g.get("importeInicial")); monto("100.01",g.get("saldoPendiente"));
            var reporte=s.get("/api/admin/reportes/deudores/"+cliente+"/guias");
            boolean encontrado=false;
            for(var guia:reporte.get("guias").get("contenido")) if(guia.get("id").asInt()==id) {
                encontrado=true; assertEquals(ChronoUnit.DAYS.between(fecha,DIA),guia.get("diasAntiguedad").asLong());
                assertEquals("MAS_90",guia.get("tramo").asString()); monto("100.01",guia.get("saldoPendiente"));
            }
            assertTrue(encontrado);
            var venta=s.get("/api/admin/reportes/ventas?clienteId="+cliente+"&desde="+fecha+"&hasta="+fecha);
            monto("100.01",venta.get("ventasPorEntrega").get("importeInicial"));
            assertEquals(1,venta.get("guias").get("totalElementos").asInt());
            var otro=s.cliente("FICTICIO duplicado global "+anios, ""); var antes=s.snapshot();
            assertEquals(409,s.enviar("POST","/api/guias",s.datosGuia(otro,numero,fecha,"100.01"),"admin.pp",UUID.randomUUID().toString()).statusCode());
            assertEquals(antes,s.snapshot());
        }
        var antes=s.snapshot();
        for(String n:List.of("12345","1234567","ABC123"))
            assertEquals(400,s.enviar("POST","/api/guias",s.datosGuia(cliente,n,DIA,"1.00"),"admin.pp",UUID.randomUUID().toString()).statusCode());
        assertEquals(400,s.enviar("POST","/api/guias",s.datosGuia(cliente,s.numero(),DIA.plusDays(1),"1.00"),"admin.pp",UUID.randomUUID().toString()).statusCode());
        assertEquals(antes,s.snapshot());
        monto("300.03",s.get("/api/clientes/"+cliente+"/estado-cuenta").get("deudaPendienteTotal"));
        monto("0",s.get("/api/admin/reportes/ventas?clienteId="+cliente+"&desde="+DIA+"&hasta="+DIA).get("ventasPorEntrega").get("importeInicial"));
    }

    @Test void conciliacionABCDEFConPagosPorApiSegunDatosInicio() throws Exception {
        // A–F de dev/DATOS_INICIO.md; resultados esperados, no aceptación manual del PO.
        int[] clientes=new int[6];
        for(int i=0;i<6;i++)clientes[i]=s.cliente("FICTICIO PREPROD "+(char)('A'+i),"");
        s.guia(clientes[0],DIA,"100"); s.guia(clientes[1],DIA.minusDays(10),"200");
        s.guia(clientes[2],DIA.minusDays(35),"150"); s.guia(clientes[3],DIA.minusDays(65),"300");
        s.guia(clientes[4],DIA.minusDays(95),"120");
        s.guia(clientes[5],DIA.minusDays(20),"40"); s.guia(clientes[5],DIA.minusDays(45),"60"); s.guia(clientes[5],DIA.minusDays(110),"80");
        s.pago(clientes[1],"80","EFECTIVO"); s.pago(clientes[2],"150","YAPE");
        s.pago(clientes[3],"100","EFECTIVO"); s.pago(clientes[3],"200","YAPE"); s.pago(clientes[4],"170","TRANSFERENCIA_BCP");
        String[] deudas={"100","120","0","0","0","180"}, creditos={"0","0","0","0","50","0"}, ingresos={"0","80","150","300","170","0"};
        int[] pagos={0,1,1,2,1,0}, guias={1,1,1,1,1,3};
        var antes=s.snapshot();
        for(int i=0;i<6;i++) {
            int c=clientes[i]; var cuenta=s.get("/api/clientes/"+c+"/estado-cuenta");
            monto(deudas[i],cuenta.get("deudaPendienteTotal")); monto(creditos[i],cuenta.get("creditoDisponible"));
            monto(creditos[i],s.get("/api/clientes/"+c+"/credito").get("creditoDisponibleTotal"));
            assertEquals(guias[i],s.get("/api/clientes/"+c+"/guias").get("content").size());
            assertEquals(pagos[i],s.get("/api/clientes/"+c+"/cobranzas").get("content").size());
            monto(deudas[i],s.get("/api/admin/reportes/deudores?clienteId="+c).get("totales").get("deudaPendienteTotal"));
            var cobranza=s.get("/api/admin/reportes/cobranzas?desde="+DIA+"&hasta="+DIA+"&clienteId="+c);
            monto(ingresos[i],cobranza.get("totales").get("neto")); assertEquals(pagos[i],cobranza.get("totales").get("cantidadIngresos").asInt());
        }
        var tramos=s.get("/api/admin/reportes/deudores?clienteId="+clientes[5]).get("totales").get("tramos");
        String[] montos={"40","60","0","80"}; for(int i=0;i<4;i++)monto(montos[i],tramos.get(i).get("importePendiente"));
        assertEquals(antes,s.snapshot());
    }

    @Test void reciboDescartadoSeRecuperaConMismoCuerpoClaveYActorSinDuplicar() throws Exception {
        int c=s.cliente("FICTICIO respuesta incierta",""); s.guia(c,DIA,"100");
        var cuerpo=Map.of("clienteId",c,"monto",new java.math.BigDecimal("130.00"),"metodoPago","EFECTIVO","fechaPago",DIA.toString(),"modoDistribucion","FIFO");
        String clave=UUID.randomUUID().toString();
        var primera=s.enviar("POST","/api/cobranzas",cuerpo,"admin.pp",clave); assertEquals(201,primera.statusCode());
        // El operador no adopta esta respuesta; simula perder el recibo, no un fallo real de red.
        var confirmado=s.snapshot();
        var replay=s.enviar("POST","/api/cobranzas",cuerpo,"admin.pp",clave);
        assertEquals(201,replay.statusCode()); assertEquals(primera.body(),replay.body()); assertEquals(confirmado,s.snapshot());
        var cambio=new HashMap<String,Object>(cuerpo); cambio.put("monto",new java.math.BigDecimal("131.00"));
        assertEquals(409,s.enviar("POST","/api/cobranzas",cambio,"admin.pp",clave).statusCode()); assertEquals(confirmado,s.snapshot());
        monto("30",s.get("/api/clientes/"+c+"/credito").get("creditoDisponibleTotal"));
    }
}
