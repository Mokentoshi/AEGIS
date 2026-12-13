package dev.aegis;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("worker")
@ConditionalOnProperty(name = "spring.mail.host")
class MailDelivery {
  final JdbcTemplate db;
  final MailSender sender;

  MailDelivery(JdbcTemplate db, MailSender sender) {
    this.db = db;
    this.sender = sender;
  }

  @Scheduled(fixedDelay = 2000)
  void dispatch() {
    for (var item :
        db.queryForList(
            """
            select seq,recipient,kind,aggregate_id,body from mail_queue m join alerts using(seq)
            join members u on u.login=m.recipient and u.tenant=alerts.tenant
            where delivered is null and attempts<8 and due<=now() and u.enabled and u.notify order by seq limit 20
            """)) {
      var message = new SimpleMailMessage();
      message.setFrom("aegis@example.invalid");
      message.setTo(item.get("recipient") + "@example.invalid");
      message.setSubject("AEGIS • " + item.get("kind"));
      message.setText(
          "Virtual transaction "
              + item.get("aggregate_id")
              + "\n"
              + item.get("body")
              + "\nEvent #"
              + item.get("seq"));
      try {
        sender.send(message);
        db.update(
            "update mail_queue set delivered=now() where seq=? and recipient=?",
            item.get("seq"),
            item.get("recipient"));
      } catch (MailException e) {
        db.update(
            "update mail_queue set attempts=attempts+1,due=now()+power(2,attempts)*interval '1"
                + " second' where seq=? and recipient=?",
            item.get("seq"),
            item.get("recipient"));
      }
    }
  }
}
