package com.incidentresolution.remediationexecution.control;
import com.fasterxml.jackson.databind.ObjectMapper;
import static com.incidentresolution.remediation.entity.RemediationStep.ActionType.SCALE_DEPLOYMENT;
/** Standalone read-only diagnostic; never starts Spring workers or invokes a remediation operation. */
public final class ReadOnlyKubernetesPreflight {
 private ReadOnlyKubernetesPreflight(){}
 public static void main(String[] args)throws Exception{
  var settings=new RemediationSettings();if(args.length>0)settings.setKubeconfig(args[0]);
  var json=new ObjectMapper().findAndRegisterModules();var client=new RestrictedKubernetesClient(settings,json);
  var provider=new KubernetesRemediationProvider(new Fabric8KubernetesGateway(client),settings,new RemediationPolicyEngine(settings));
  var snapshot=provider.snapshot(new RemediationProvider.Command(SCALE_DEPLOYMENT,"incident-demo","demo-service",null,2));
  System.out.println(json.writerWithDefaultPrettyPrinter().writeValueAsString(snapshot));
 }
}
