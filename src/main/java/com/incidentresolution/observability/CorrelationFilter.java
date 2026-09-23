package com.incidentresolution.observability;
import jakarta.servlet.*;import jakarta.servlet.http.*;import java.io.IOException;import java.util.UUID;import org.springframework.web.filter.OncePerRequestFilter;import org.springframework.stereotype.Component;import org.springframework.core.annotation.Order;import org.springframework.core.Ordered;import org.slf4j.MDC;import io.micrometer.tracing.Tracer;import org.springframework.beans.factory.ObjectProvider;
/** Request IDs are trace attributes, never metric labels. W3C trace context crosses the outbox/Kafka boundary. */
@Component @Order(Ordered.HIGHEST_PRECEDENCE+10)
public class CorrelationFilter extends OncePerRequestFilter {
 private final ObjectProvider<Tracer> tracer;public CorrelationFilter(ObjectProvider<Tracer> t){tracer=t;}
 protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
  String id=request.getHeader("X-Correlation-ID");try{id=UUID.fromString(id).toString();}catch(Exception invalid){id=UUID.randomUUID().toString();}
  response.setHeader("X-Correlation-ID",id);var t=tracer.getIfAvailable();if(t!=null&&t.currentSpan()!=null)t.currentSpan().tag("request.correlation.id",id);
  try(var scope=MDC.putCloseable("correlationId",id)){chain.doFilter(request,response);}
 }
}
