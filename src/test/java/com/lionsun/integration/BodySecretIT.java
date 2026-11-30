package com.lionsun.integration;

import com.lionsun.testsupport.ServidorPreproduccion;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.Isolated;
import tools.jackson.databind.json.JsonMapper;
import static com.lionsun.testsupport.ServidorPreproduccion.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("integration") @Isolated("Un SQL efímero por vez")
class BodySecretIT {
    @Test void cuatroEmpresasRolesConfiguracionYConsultasSinEscrituras() throws Exception {
        try(var s=new ServidorPreproduccion()) {
            var json=JsonMapper.builder().build();
            String ruta="/api/admin/reportes/body-secret";
            assertEquals(503,s.enviar("GET",ruta,null,"admin.pp",null).statusCode());
            int[] ids=new int[4]; String[] docs={"20000000001","20000000002","20000000003","20000000004"};
            for(int i=0;i<4;i++)ids[i]=s.cliente("FICTICIA Body Secret "+i,docs[i]);
            s.guia(ids[0],DIA,"100.01"); s.guia(ids[1],DIA,"200.02"); s.pago(ids[1],"80.01","TRANSFERENCIA_BCP");
            s.guia(ids[2],DIA,"50.03"); s.pago(ids[2],"70.04","TRANSFERENCIA_BCP");
            s.guia(ids[3],DIA,"0.07");
            String miembros=""; for(int i=0;i<4;i++)miembros+=(i==0?"":",")+ids[i]+":"+docs[i];
            s.configurarBody("true",miembros); var antes=s.snapshot();
            for(String rol:List.of("admin.pp","lector.pp")) {
                var http=s.enviar("GET",ruta,null,rol,null); assertEquals(200,http.statusCode()); var r=json.readTree(http.body());
                assertEquals("BODY_SECRET",r.get("codigo").asString()); assertEquals("PEN",r.get("moneda").asString());
                assertEquals(4,r.get("empresas").size()); monto("220.09",r.get("deudaTotal"));
                String[] deudas={"100.01","120.01","0","0.07"};
                for(int i=0;i<4;i++) {
                    var empresa=r.get("empresas").get(i); assertEquals(ids[i],empresa.get("clienteId").asInt());
                    assertEquals(docs[i],empresa.get("documento").asString()); assertEquals("FICTICIA Body Secret "+i,empresa.get("razonSocial").asString());
                    monto(deudas[i],empresa.get("deudaPendiente")); monto(i==2?"20.01":"0",empresa.get("creditoDisponible"));
                    var cuenta=s.get("/api/clientes/"+ids[i]+"/estado-cuenta"); monto(deudas[i],cuenta.get("deudaPendienteTotal"));
                    monto(i==2?"20.01":"0",cuenta.get("creditoDisponible"));
                }
            }
            assertEquals(403,s.enviar("GET",ruta,null,"seller.pp",null).statusCode());
            assertEquals(401,s.enviar("GET",ruta,null,null,null).statusCode()); assertEquals(antes,s.snapshot());
            // RUC discordante en SQL real: no entrega un conjunto parcial; restauración de fixture.
            try {
                s.jdbc.update("UPDATE dbo.cliente SET documento='20000000009' WHERE id=?",ids[3]);
                var fallo=s.enviar("GET",ruta,null,"lector.pp",null); assertEquals(503,fallo.statusCode());
                var e=json.readTree(fallo.body()); assertEquals("BODY_SECRET_CONFIGURACION_INVALIDA",e.get("codigo").asString()); assertFalse(e.has("deudaTotal"));
            } finally { s.jdbc.update("UPDATE dbo.cliente SET documento=? WHERE id=?",docs[3],ids[3]); }
            assertEquals(antes,s.snapshot());
            for(String configuracion:List.of("",ids[0]+":"+docs[0],miembros.replace(ids[3]+":"+docs[3],ids[0]+":"+docs[3]),
                    miembros.replace(ids[3]+":"+docs[3],"2147483647:"+docs[3]))) {
                s.configurarBody("true",configuracion);
                var fallo=s.enviar("GET",ruta,null,"admin.pp",null); assertEquals(503,fallo.statusCode());
                assertEquals("BODY_SECRET_CONFIGURACION_INVALIDA",json.readTree(fallo.body()).get("codigo").asString());
                assertFalse(json.readTree(fallo.body()).has("deudaTotal")); assertEquals(antes,s.snapshot());
            }
        }
    }
}
