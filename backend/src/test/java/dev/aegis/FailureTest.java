package dev.aegis;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;

class FailureTest {
  @Test
  void brokerFailureRetainsAndDelaysHead() {
    var db = mock(JdbcTemplate.class);
    @SuppressWarnings("unchecked")
    KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    Map<String, Object> first =
        Map.of("seq", 1L, "ready", true, "k", "tenant:id", "payload", "{}", "attempts", 0);
    when(db.queryForList(anyString())).thenReturn(List.of(first, first));
    when(kafka.send(anyString(), anyString(), anyString()))
        .thenThrow(new IllegalStateException("broker offline"));
    new Delivery(db, kafka).publish();
    verify(kafka, times(1)).send("aegis.v1", "tenant:id", "{}");
    verify(db).update(startsWith("update outbox"), anyInt(), eq(1L));
    verify(db, never()).update(startsWith("delete"), anyLong());
  }
}
