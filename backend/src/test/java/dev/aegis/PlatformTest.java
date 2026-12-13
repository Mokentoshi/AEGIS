package dev.aegis;

import static dev.aegis.Lifecycle.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"demo=true", "SEED_TX=0"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class PlatformTest {
  static EmbeddedPostgres pg;

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry props) throws Exception {
    pg = EmbeddedPostgres.builder().start();
    props.add("spring.datasource.url", () -> pg.getJdbcUrl("postgres", "postgres"));
    props.add("DEMO_PASSWORD", () -> UUID.randomUUID().toString());
  }

  @AfterAll
  static void close() throws Exception {
    pg.close();
  }

  @Autowired Book book;
  @Autowired JdbcTemplate db;
  @Autowired MockMvc mvc;
  Actor admin = new Actor("atlas", "admin", "SUPER_ADMIN");

  Book.Payment payment(int i, String amount) {
    return new Book.Payment("AC-" + i, "AC-" + (i + 1), new BigDecimal(amount), "US");
  }

  @Test
  void race() throws Exception {
    db.update("update accounts set opening=100,balance=100 where tenant='atlas' and id='AC-1001'");
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var start = new CountDownLatch(1);
      var jobs = new ArrayList<Future<Object>>();
      for (int i = 0; i < 24; i++)
        jobs.add(
            executor.submit(
                () -> {
                  start.await();
                  return book.create(admin, UUID.randomUUID().toString(), payment(1001, "80"))
                      .get("state");
                }));
      start.countDown();
      int successful = 0;
      for (var job : jobs) if ("COMPLETED".equals(job.get(20, TimeUnit.SECONDS))) successful++;
      assertThat(successful).isOne();
    }
    assertThat(
            db.queryForObject(
                "select balance from accounts where tenant='atlas' and id='AC-1001'",
                BigDecimal.class))
        .isEqualByComparingTo("20");
  }

  @Test
  void replayAndCompensation() {
    var transfer = book.create(admin, "once", payment(1003, "11.70"));
    assertThat(book.create(admin, "once", payment(1003, "11.7"))).isEqualTo(transfer);
    assertThatThrownBy(() -> book.create(admin, "once", payment(1003, "12")))
        .hasMessageContaining("409");
    String id = (String) transfer.get("id");
    assertThat(book.decide(admin, id, "reverse", "test")).containsEntry("state", "REVERSED");
    assertThatThrownBy(() -> book.decide(admin, id, "reverse", "again"))
        .hasMessageContaining("409");
    assertThat(
            db.queryForObject(
                "select sum(delta) from legs where id=? and account='AC-1003'",
                BigDecimal.class,
                id))
        .isZero();
  }

  @Test
  void review() {
    for (int i : List.of(1005, 1007)) {
      var t = book.create(admin, "hold" + i, payment(i, "21000"));
      assertThat(t).containsEntry("state", "UNDER_REVIEW");
      var id = (String) t.get("id");
      book.decide(admin, id, "claim", "");
      book.decide(admin, id, "comment", "checked");
      assertThat(book.decide(admin, id, i == 1005 ? "approve" : "reject", "done"))
          .containsEntry("state", i == 1005 ? "COMPLETED" : "REJECTED");
      assertThat(
              db.queryForObject(
                  "select reserved from accounts where tenant='atlas' and id=?",
                  BigDecimal.class,
                  "AC-" + i))
          .isZero();
    }
  }

  @Test
  void security() throws Exception {
    mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/transactions").with(user("admin"))).andExpect(status().isForbidden());
    mvc.perform(get("/api/members").with(user("viewer"))).andExpect(status().isForbidden());
    mvc.perform(get("/api/accounts").with(user("north")))
        .andExpect(jsonPath("$.length()").value(1));
    var t = book.create(admin, "private", payment(1011, "5"));
    mvc.perform(get("/api/transactions/" + t.get("id")).with(user("north")))
        .andExpect(status().isNotFound());
    mvc.perform(get("/api/overview").with(user("admin"))).andExpect(jsonPath("$.series").isArray());
    mvc.perform(
            post("/api/transactions")
                .with(user("viewer"))
                .with(csrf())
                .header("Idempotency-Key", "x")
                .contentType("application/json")
                .content(
                    """
                    {"src":"AC-1001","dst":"AC-1002","amount":"5.00","country":"GB"}
                    """))
        .andExpect(status().isForbidden());
  }

  @Test
  void duplicateEvent() {
    var listener = new Inbox(db);
    String event =
        """
        {"seq":88,"tenant":"atlas","kind":"Login","aggregate_id":"admin","detail":"","at":"2026-01-01T10:00:00Z","version":1}
        """;
    listener.consume(event);
    listener.consume(event);
    assertThat(db.queryForObject("select count(*) from alerts where seq=88", Integer.class))
        .isOne();
  }

  @Test
  void generatedAmounts() {
    var rng = new Random(7);
    for (int i = 0; i < 50; i++) {
      var p =
          payment(1013 + i % 40, BigDecimal.valueOf(1 + rng.nextInt(100000), 2).toPlainString());
      book.create(admin, "prop" + i, p);
    }
    assertThat(db.queryForObject("select sum(delta) from legs", BigDecimal.class)).isZero();
    assertThat(db.queryForObject("select bool_and(valid) from integrity", Boolean.class)).isTrue();
    assertThatThrownBy(() -> db.update("delete from journal")).hasMessageContaining("Append only");
    assertThatThrownBy(() -> db.update("update audit set detail='edited'"))
        .hasMessageContaining("Append only");
  }

  @Test
  void domain() {
    assertThatThrownBy(() -> COMPLETED.next(CREATED)).isInstanceOf(IllegalStateException.class);
    assertThat(PENDING.next(FAILED)).isEqualTo(FAILED);
    var facts =
        new Risk.Facts(
            new BigDecimal("25000"),
            new BigDecimal("26000"),
            BigDecimal.ONE,
            8,
            true,
            true,
            true,
            2);
    assertThat(Risk.assess(facts, Risk.defaults(), Map.of()).score()).isEqualTo(100);
    assertThat(
            Risk.assess(facts, List.of(new Risk.Rule("custom", 10, f -> true)), Map.of("custom", 0))
                .score())
        .isZero();
  }

  @Test
  void architecture() {
    var classes =
        new com.tngtech.archunit.core.importer.ClassFileImporter()
            .importClasses(Risk.class, Lifecycle.class);
    com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("org.springframework..", "java.sql..")
        .check(classes);
  }
}
