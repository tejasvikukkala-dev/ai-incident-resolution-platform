package com.incidentresolution.remediationexecution.control;
import java.time.Duration;
import java.util.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
@Component
public class ExecutionLock {
 private static final DefaultRedisScript<Long> RENEW=new DefaultRedisScript<>("if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('pexpire',KEYS[1],ARGV[2]) else return 0 end",Long.class);
 private static final DefaultRedisScript<Long> RELEASE=new DefaultRedisScript<>("if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end",Long.class);
 private final StringRedisTemplate redis;
 public ExecutionLock(StringRedisTemplate redis){this.redis=redis;}
 public void acquire(String workload,UUID token){try{if(!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(workload),token.toString(),Duration.ofSeconds(180))))throw new ControlFailure("WORKLOAD_LOCKED");}catch(ControlFailure e){throw e;}catch(Exception e){throw new ControlFailure("REDIS_LOCK_UNAVAILABLE");}}
 public void renew(String workload,UUID token){try{if(!Long.valueOf(1).equals(redis.execute(RENEW,List.of(key(workload)),token.toString(),"180000")))throw new ControlFailure("EXECUTION_LOCK_LOST");}catch(ControlFailure e){throw e;}catch(Exception e){throw new ControlFailure("REDIS_LOCK_UNAVAILABLE");}}
 public void release(String workload,UUID token){try{redis.execute(RELEASE,List.of(key(workload)),token.toString());}catch(Exception ignored){/* TTL releases only Redis; PostgreSQL fence is authoritative. */}}
 private String key(String workload){return "remediation:workload:"+workload;}
}
