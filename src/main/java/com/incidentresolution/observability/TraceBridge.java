package com.incidentresolution.observability;
import io.micrometer.tracing.*;import io.micrometer.tracing.propagation.Propagator;import org.springframework.beans.factory.ObjectProvider;import org.springframework.stereotype.Component;import java.util.*;
@Component
public class TraceBridge {
 private final ObjectProvider<Tracer> tracers;private final ObjectProvider<Propagator> propagators;
 public TraceBridge(ObjectProvider<Tracer> t,ObjectProvider<Propagator> p){tracers=t;propagators=p;}
 public String capture(){var t=tracers.getIfAvailable();if(t==null||t.currentSpan()==null)return null;var c=t.currentSpan().context();return "00-"+c.traceId()+"-"+c.spanId()+"-"+(Boolean.TRUE.equals(c.sampled())?"01":"00");}
 public void parent(String parent,String correlation,Runnable task){var t=tracers.getIfAvailable();var p=propagators.getIfAvailable();if(t==null||p==null||parent==null||!parent.matches("00-[a-f0-9]{32}-[a-f0-9]{16}-0[01]")){task.run();return;}
  Span s=p.extract(Map.of("traceparent",parent),(Map<String,String> c,String key)->c.get(key)).name("workflow.dispatch").start();s.tag("correlation.id",correlation);
  try(var scope=t.withSpan(s)){task.run();}finally{s.end();}
 }
}
