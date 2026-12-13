package dev.aegis;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(-105)
class EdgeFilter extends OncePerRequestFilter {
  record Window(long minute, int count) {}

  final Map<String, Window> limits = new ConcurrentHashMap<>();

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    var correlation = request.getHeader("X-Correlation-ID");
    if (correlation == null || !correlation.matches("[a-zA-Z0-9_-]{1,80}"))
      correlation = UUID.randomUUID().toString();
    response.setHeader("X-Correlation-ID", correlation);
    var trace = io.opentelemetry.api.trace.Span.current().getSpanContext();
    if (trace.isValid()) response.setHeader("X-Trace-ID", trace.getTraceId());
    try (var ignored = MDC.putCloseable("correlation", correlation)) {
      if (request.getContentLengthLong() > 65536) {
        response.sendError(413);
        return;
      }
      if (request.getRequestURI().equals("/api/login") && request.getMethod().equals("POST")) {
        long minute = System.currentTimeMillis() / 60000;
        limits.values().removeIf(w -> w.minute < minute);
        var current =
            limits.compute(
                request.getRemoteAddr(),
                (ip, w) -> new Window(minute, w == null || w.minute != minute ? 1 : w.count + 1));
        if (current.count > 30) {
          response.setHeader("Retry-After", "60");
          response.sendError(429);
          return;
        }
      }
      chain.doFilter(request, response);
    }
  }
}
