package com.incidentresolution.remediationexecution.control;
import org.junit.jupiter.api.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import org.springframework.data.redis.core.*;
import java.util.*;
class ExecutionLockTest {
 StringRedisTemplate redis=mock(StringRedisTemplate.class);ValueOperations<String,String> values=mock(ValueOperations.class);ExecutionLock lock=new ExecutionLock(redis);UUID token=UUID.randomUUID();
 @BeforeEach void setup(){when(redis.opsForValue()).thenReturn(values);}
 @Test void duplicateWorkloadRejected(){when(values.setIfAbsent(anyString(),anyString(),any(java.time.Duration.class))).thenReturn(false);assertThatThrownBy(()->lock.acquire("local:incident-demo:demo-service",token)).hasMessage("WORKLOAD_LOCKED");}
 @Test void redisFailureFailsClosed(){when(values.setIfAbsent(anyString(),anyString(),any(java.time.Duration.class))).thenThrow(new IllegalStateException());assertThatThrownBy(()->lock.acquire("w",token)).hasMessage("REDIS_LOCK_UNAVAILABLE");}
 @Test void tokenMismatchFailsRenewal(){when(redis.execute(any(org.springframework.data.redis.core.script.RedisScript.class),anyList(),any(Object[].class))).thenReturn(0L);assertThatThrownBy(()->lock.renew("w",token)).hasMessage("EXECUTION_LOCK_LOST");}
}
