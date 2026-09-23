"""Local-only bounded synthetic HTTP workload. No user-supplied code or commands."""
import json,time,threading,urllib.request,resource,os
from http.server import ThreadingHTTPServer,BaseHTTPRequestHandler
lock=threading.Lock();mode='healthy';counts={'200':0,'500':0};buckets={v:0 for v in [.05,.1,.25,.5,1.0]};total=0.0;sequence=0
class Handler(BaseHTTPRequestHandler):
 def log_message(self,*args):pass
 def do_POST(self):
  global mode
  if self.path!='/mode':self.send_error(404);return
  length=int(self.headers.get('Content-Length',0))
  if length>100:self.send_error(413);return
  try:value=json.loads(self.rfile.read(length))['mode'];assert value in ['healthy','degraded']
  except Exception:self.send_error(400);return
  with lock:mode=value
  self.send_response(200);self.end_headers();self.wfile.write(json.dumps({'mode':mode,'synthetic':True}).encode())
 def do_GET(self):
  global sequence,total
  if self.path=='/health':self.send_response(200);self.end_headers();self.wfile.write(b'UP');return
  if self.path=='/metrics':
   with lock:
    lines=[f'http_server_requests_seconds_count{{status="{k}"}} {v}' for k,v in counts.items()]
    lines += [f'http_server_requests_seconds_bucket{{le="{k}"}} {v}' for k,v in buckets.items()]
    lines += [f'http_server_requests_seconds_bucket{{le="+Inf"}} {sum(counts.values())}',f'http_server_requests_seconds_sum {total}']
   usage=resource.getrusage(resource.RUSAGE_SELF);rss=int(open('/proc/self/statm').read().split()[1])*os.sysconf('SC_PAGE_SIZE')
   lines += [f'process_cpu_seconds_total {usage.ru_utime+usage.ru_stime}',f'process_resident_memory_bytes {rss}','process_memory_limit_bytes 134217728']
   self.send_response(200);self.send_header('Content-Type','text/plain; version=0.0.4');self.end_headers();self.wfile.write(('\n'.join(lines)+'\n').encode());return
  if self.path!='/work':self.send_error(404);return
  start=time.monotonic()
  with lock:sequence+=1;bad=mode=='degraded';failure=bad and sequence%3==0
  time.sleep(.2 if bad else .005)
  status='500' if failure else '200';elapsed=time.monotonic()-start
  with lock:
   counts[status]+=1;total+=elapsed
   for bound in buckets:
    if elapsed<=bound:buckets[bound]+=1
  self.send_response(int(status));self.end_headers();self.wfile.write(b'Synthetic local workload')
def traffic():
 while True:
  try:urllib.request.urlopen('http://127.0.0.1:8090/work',timeout=2).read()
  except Exception:pass
  time.sleep(.25)
threading.Thread(target=traffic,daemon=True).start();ThreadingHTTPServer(('0.0.0.0',8090),Handler).serve_forever()
