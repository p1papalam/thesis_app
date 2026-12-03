package kz.thesis.shared.api;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import kz.thesis.configuration.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
/** Enforces JSON body size even for chunked requests (no Content-Length). */
@Component
public class RequestBodyLimitFilter extends OncePerRequestFilter {
    private final AppProperties properties;
    public RequestBodyLimitFilter(AppProperties properties) { this.properties = properties; }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        if (!request.getServletPath().equals(properties.api().eventsPath())) { chain.doFilter(request, response); return; }
        int max = properties.ingestion().maxBodyBytes();
        if (request.getContentLengthLong() > max) { response.sendError(413); return; }
        byte[] body = request.getInputStream().readNBytes(max + 1);
        if (body.length > max) { response.sendError(413); return; }
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override public ServletInputStream getInputStream() {
                var stream = new ByteArrayInputStream(body);
                return new ServletInputStream() {
                    public int read() { return stream.read(); }
                    public boolean isFinished() { return stream.available() == 0; }
                    public boolean isReady() { return true; }
                    public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException(); }
                };
            }
            @Override public BufferedReader getReader() { return new BufferedReader(new InputStreamReader(getInputStream(), java.nio.charset.StandardCharsets.UTF_8)); }
        }, response);
    }
}
