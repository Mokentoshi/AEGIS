package dev.aegis;

import java.util.*;

public enum Lifecycle {
  CREATED,
  VALIDATING,
  PENDING,
  PROCESSING,
  UNDER_REVIEW,
  APPROVED,
  COMPLETED,
  REJECTED,
  FAILED,
  REVERSED;

  public Lifecycle next(Lifecycle target) {
    boolean valid =
        switch (this) {
          case CREATED -> target == VALIDATING;
          case VALIDATING -> target == PENDING || target == REJECTED;
          case PENDING -> target == PROCESSING || target == UNDER_REVIEW || target == FAILED;
          case UNDER_REVIEW -> target == APPROVED || target == REJECTED;
          case APPROVED -> target == PROCESSING;
          case PROCESSING -> target == COMPLETED || target == FAILED;
          case COMPLETED -> target == REVERSED;
          default -> false;
        };
    if (!valid) throw new IllegalStateException(this + " -> " + target);
    return target;
  }
}
