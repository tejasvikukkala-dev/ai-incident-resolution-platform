package com.incidentresolution.remediationexecution.control;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import io.fabric8.kubernetes.client.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class Fabric8GatewayTest {
 HttpServer server;List<JsonNode> writes;ObjectMapper json=new ObjectMapper();Fabric8KubernetesGateway gateway;
 @BeforeEach void setup()throws Exception{
  writes=new ArrayList<>();server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",exchange->{String path=exchange.getRequestURI().getPath(),response;
   if(path.endsWith("/scale")){response="{\"apiVersion\":\"autoscaling/v1\",\"kind\":\"Scale\",\"metadata\":{\"name\":\"demo-service\",\"namespace\":\"incident-demo\",\"uid\":\"uid\",\"resourceVersion\":\"rv\"},\"spec\":{\"replicas\":1}}";}
   else{response="{\"apiVersion\":\"v1\",\"kind\":\"Pod\",\"metadata\":{\"name\":\"pod\",\"namespace\":\"incident-demo\",\"uid\":\"puid\",\"resourceVersion\":\"prv\"}}";}
   if(!exchange.getRequestMethod().equals("GET"))writes.add(json.readTree(exchange.getRequestBody()));
   byte[] b=response.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,b.length);exchange.getResponseBody().write(b);exchange.close();
  });server.start();var credentials=mock(RestrictedKubernetesClient.class);
  when(credentials.open()).thenAnswer(call->new KubernetesClientBuilder().withConfig(new ConfigBuilder().withAutoConfigure(false).withMasterUrl("http://127.0.0.1:"+server.getAddress().getPort()).withRequestRetryBackoffLimit(0).build()).build());gateway=new Fabric8KubernetesGateway(credentials);
 }
 @AfterEach void close(){server.stop(0);}
 @Test void scaleSendsExactlyOneVersionedSubresourceWrite(){gateway.scale("incident-demo","demo-service","uid","rv",2);assertThat(writes).hasSize(1);assertThat(writes.get(0).path("metadata").path("resourceVersion").asText()).isEqualTo("rv");assertThat(writes.get(0).path("spec").path("replicas").asInt()).isEqualTo(2);}
 @Test void podDeletionCarriesServerSidePrecondition(){gateway.deletePod("incident-demo","pod","puid","prv");assertThat(writes).hasSize(1);assertThat(writes.get(0).path("preconditions").path("resourceVersion").asText()).isEqualTo("prv");}
 @Test void changedObjectNeverWritten(){assertThatThrownBy(()->gateway.scale("incident-demo","demo-service","wrong-uid","rv",2)).hasMessage("KUBERNETES_STATE_CHANGED");assertThat(writes).isEmpty();}
}
