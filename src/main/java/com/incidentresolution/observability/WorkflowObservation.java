package com.incidentresolution.observability;
import io.micrometer.core.instrument.*;import io.micrometer.tracing.*;import org.aspectj.lang.*;import org.aspectj.lang.annotation.*;import org.springframework.stereotype.Component;import org.springframework.beans.factory.ObjectProvider;import java.util.concurrent.TimeUnit;
@Aspect @Component
public class WorkflowObservation {
 private final MeterRegistry metrics;private final ObjectProvider<Tracer> tracers;
 public WorkflowObservation(MeterRegistry m,ObjectProvider<Tracer> t){metrics=m;tracers=t;}
 @Around("execution(* com.incidentresolution.ai.provider.OllamaClient.call(..)) || execution(* com.incidentresolution.ai.service.RagService.build(..)) || execution(* com.incidentresolution.knowledge.service.KnowledgeServiceImpl.similar(..)) || execution(* com.incidentresolution.remediationexecution.service.*.verify(..)) || execution(* com.incidentresolution.remediationexecution.service.RemediationExecutionServiceImpl.execute(..)) || execution(* com.incidentresolution.remediationexecution.service.PrometheusVerificationProvider.verifyWindow(..)) || execution(* com.incidentresolution.remediationexecution.control.KubernetesRemediationProvider.execute(..)) || execution(* com.incidentresolution.remediationexecution.control.KubernetesRemediationProvider.rollback(..)) || execution(* com.incidentresolution..repository.*.*(..))")
 public Object observe(ProceedingJoinPoint point)throws Throwable{
  String type=point.getSignature().getDeclaringTypeName();String operation=type.contains("repository")?"database":type.contains("OllamaClient")?"ai":type.contains("RagService")?"rag":type.contains("KnowledgeService")?"similarity":point.getSignature().getName().startsWith("verify")?"verification":"remediation";
  var tracer=tracers.getIfAvailable();Span span=tracer==null?null:tracer.nextSpan().name("platform."+operation).start();String capability="none";if(operation.equals("ai")){String value=String.valueOf(point.getArgs()[2]);capability=java.util.Set.of("analysis","recommendation","summary","runbook","postmortem","embedding").contains(value)?value:"other";}
  long start=System.nanoTime();String outcome="success";
  try(var scope=tracer==null?null:tracer.withSpan(span)){return point.proceed();}catch(Throwable failure){outcome="failure";if(span!=null)span.tag("error.type",failure.getClass().getSimpleName());throw failure;}finally{if(operation.equals("ai"))metrics.timer("platform.ai.duration","outcome",outcome,"capability",capability).record(System.nanoTime()-start,TimeUnit.NANOSECONDS);else metrics.timer("platform."+operation+".duration","outcome",outcome).record(System.nanoTime()-start,TimeUnit.NANOSECONDS);if(span!=null)span.end();}
 }
}
