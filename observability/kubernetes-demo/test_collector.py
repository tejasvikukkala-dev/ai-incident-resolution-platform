import copy
import importlib.util
from pathlib import Path
import unittest
spec = importlib.util.spec_from_file_location('collector', Path(__file__).with_name('collector.py'))
c = importlib.util.module_from_spec(spec)
spec.loader.exec_module(c)

METRICS = '''http_server_requests_seconds_count{status="200"} 120
http_server_requests_seconds_count{status="500"} 0
http_server_requests_seconds_bucket{le="0.05"} 120
http_server_requests_seconds_bucket{le="+Inf"} 120
http_server_requests_seconds_sum 0.6
process_cpu_seconds_total 2.4
process_resident_memory_bytes 16777216
process_memory_limit_bytes 999
'''
class Fake:
    def __init__(self):
        self.deployment = {'metadata':{'uid':'deployment-uid','generation':1},'spec':{'replicas':1},'status':{'availableReplicas':1,'observedGeneration':1}}
        self.pod = {'metadata':{'name':'demo-pod','uid':'pod-uid','ownerReferences':[{'controller':True,'kind':'ReplicaSet','name':'demo-rs','uid':'rs-uid'}]},'spec':{'containers':[{'name':'demo','resources':{'limits':{'cpu':'250m','memory':'128Mi'}}}]},'status':{'conditions':[{'type':'Ready','status':'True'}],'containerStatuses':[{'name':'demo','restartCount':0}]}}
        self.rs = {'metadata':{'uid':'rs-uid','ownerReferences':[{'controller':True,'kind':'Deployment','name':'demo-service','uid':'deployment-uid'}]}}
        self.metrics=METRICS
    def get(self,path,deadline,text=False):
        if text:return self.metrics
        if '/deployments/' in path:return self.deployment
        if '/replicasets/' in path:return self.rs
        return {'items':[self.pod]}

class CollectorTests(unittest.TestCase):
    def test_real_measurements_and_declared_limits_are_preserved(self):
        result=c.collect(Fake())
        self.assertIn('process_cpu_seconds_total{namespace="incident-demo",deployment="demo-service",pod="demo-pod",pod_uid="pod-uid"} 2.4',result)
        self.assertIn('} 0.25',result)
        self.assertIn('} 134217728.0',result)
        self.assertNotIn('} 999',result)
        self.assertIn('incident_demo_ready_pods 1',result)
    def test_missing_measurements_are_not_replaced_with_zero(self):
        api=Fake();api.metrics=api.metrics.replace('process_cpu_seconds_total 2.4\n','')
        with self.assertRaises(ValueError):c.collect(api)
    def test_missing_resource_limit_fails_closed(self):
        api=Fake();del api.pod['spec']['containers'][0]['resources']['limits']['cpu']
        with self.assertRaises(KeyError):c.collect(api)
    def test_unrelated_owner_cannot_supply_evidence(self):
        api=Fake();api.rs['metadata']['ownerReferences'][0]['uid']='unrelated'
        output=c.collect(api)
        self.assertIn('incident_demo_owned_pods 0',output)
        self.assertNotIn('process_cpu_seconds_total',output)
    def test_unready_workload_is_reported_truthfully(self):
        api=Fake();api.pod['status']['conditions'][0]['status']='False';api.deployment['status']['availableReplicas']=0
        output=c.collect(api)
        self.assertIn('incident_demo_ready_pods 0',output)
        self.assertIn('incident_demo_workload_available_replicas 0',output)
    def test_unknown_labels_are_rejected(self):
        with self.assertRaises(ValueError):c.measured_lines(METRICS.replace('status="200"','service="other"'),'pod="test"')
    def test_nonfinite_values_are_rejected(self):
        with self.assertRaises(ValueError):c.measured_lines(METRICS.replace(' 2.4',' NaN'),'pod="test"')
    def test_quantity_parsing(self):
        self.assertEqual(c.cpu_quantity('250m'),.25)
        self.assertEqual(c.memory_quantity('128Mi'),134217728)
        with self.assertRaises(ValueError):c.cpu_quantity('0')

if __name__ == '__main__':unittest.main()
