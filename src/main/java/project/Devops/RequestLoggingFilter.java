package project.Devops;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Logs each API request as one structured line (Micrometer adds the trace id) and sets security headers. */
@Component
public class RequestLoggingFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return request.getRequestURI().startsWith("/actuator"); // probes and scrapes are noise
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		long start = System.nanoTime();
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
		try {
			chain.doFilter(request, response);
			write(request, response.getStatus(), start, null);
		}
		catch (ServletException | IOException | RuntimeException ex) {
			write(request, 500, start, ex);
			throw ex;
		}
	}

	private void write(HttpServletRequest request, int status, long start, Exception error) {
		Level level = status >= 500 ? Level.ERROR : status >= 400 ? Level.WARN : Level.INFO;
		log.atLevel(level)
			.addKeyValue("method", request.getMethod())
			.addKeyValue("path", request.getRequestURI())
			.addKeyValue("status", status)
			.addKeyValue("durationMs", (System.nanoTime() - start) / 1_000_000)
			.setCause(error)
			.log(error == null ? "request completed" : "request failed");
	}

}
