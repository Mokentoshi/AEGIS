package dev.aegis;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Predicate;

public final class Risk {
  public record Facts(
      BigDecimal amount,
      BigDecimal limit,
      BigDecimal average,
      int recent,
      boolean duplicate,
      boolean changed,
      boolean newUser,
      int hour) {}

  public record Rule(String name, int weight, Predicate<Facts> applies) {}

  public record Result(int score, String reasons) {}

  public static List<Rule> defaults() {
    return List.of(
        new Rule("Velocity", 35, f -> f.recent >= 4),
        new Rule("Large amount", 60, f -> f.amount.compareTo(new BigDecimal("20000")) >= 0),
        new Rule(
            "Near limit",
            20,
            f -> f.amount.compareTo(f.limit.multiply(new BigDecimal("0.8"))) >= 0),
        new Rule(
            "Outlier",
            20,
            f -> f.average != null && f.amount.compareTo(f.average.multiply(BigDecimal.TEN)) > 0),
        new Rule("Geographic change", 15, Facts::changed),
        new Rule("Duplicate", 45, Facts::duplicate),
        new Rule("New actor", 5, Facts::newUser),
        new Rule("Night UTC", 5, f -> f.hour < 5));
  }

  public static Result assess(Facts facts, List<Rule> rules, Map<String, Integer> weights) {
    int score = 0;
    var why = new StringJoiner(", ");
    for (var rule : rules) {
      int points = weights.getOrDefault(rule.name, rule.weight);
      if (points > 0 && rule.applies.test(facts)) {
        score += points;
        why.add(rule.name + " +" + points);
      }
    }
    return new Result(Math.min(100, score), why.toString());
  }
}
