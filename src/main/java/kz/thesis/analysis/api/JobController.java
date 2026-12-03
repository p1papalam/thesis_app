package kz.thesis.analysis.api;
import java.util.UUID;
import kz.thesis.analysis.application.port.AnalysisJobRepository;
import kz.thesis.shared.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("${app.api.jobs-path}")
public class JobController {
    private final AnalysisJobRepository jobs;
    public JobController(AnalysisJobRepository jobs) { this.jobs=jobs; }
    @GetMapping("/{id}") public AnalysisJobRepository.JobView find(@PathVariable UUID id) {
        return jobs.find(id).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Job not found"));
    }
}
