$ErrorActionPreference='Stop'
Add-Type @'
using System;using System.Net;using System.Net.Sockets;using System.IO;using System.Text;using System.Threading.Tasks;
public class Cliente04Fixture {
 public static Task Servir(TcpListener l){return Task.Run(()=>{for(int i=0;i<9;i++)using(var c=l.AcceptTcpClient()){
 var s=c.GetStream();var r=new StreamReader(s);string linea=r.ReadLine();while(!String.IsNullOrEmpty(r.ReadLine())){}
 var bytes=Encoding.ASCII.GetBytes("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}");s.Write(bytes,0,bytes.Length);
 }});}
}
'@
$l=New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback,0);$l.Start();$trabajo=[Cliente04Fixture]::Servir($l)
$s=New-Object Microsoft.PowerShell.Commands.WebRequestSession
try {
 $uri='http://127.0.0.1:'+$l.LocalEndpoint.Port+'/fixture'
 $mediciones=@()
 for($i=0;$i -lt 9;$i++){
  $reloj=[Diagnostics.Stopwatch]::StartNew()
  $r=Invoke-WebRequest $uri -Method Get -UseBasicParsing -WebSession $s -TimeoutSec 45 -MaximumRedirection 0
  $reloj.Stop();if($r.StatusCode -ne 200){throw 'Fixture no respondio 200'}
  if($i -gt 0){$mediciones+=$reloj.Elapsed.TotalMilliseconds; 'CLIENTE_FIXTURE muestra='+$i+' ms='+$reloj.Elapsed.TotalMilliseconds.ToString('F1')}
 }
 $ordenadas=@($mediciones | Sort-Object)
 'CLIENTE_FIXTURE mediana_ms='+(($ordenadas[3]+$ordenadas[4])/2).ToString('F1')
 if(!$trabajo.Wait(3000)){throw 'Fixture pendiente'}
} finally {$l.Stop();$s.Headers.Clear()}
