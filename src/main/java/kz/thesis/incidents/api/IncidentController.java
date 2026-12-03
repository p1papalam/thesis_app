package kz.thesis.incidents.api;
import java.util.*;
import kz.thesis.configuration.QueryProperties;
import kz.thesis.incidents.application.port.IncidentRepository;
import kz.thesis.incidents.domain.Incident;
import kz.thesis.shared.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("${app.api.incidents-path}")
public class IncidentController {
    private final IncidentRepository incidents;private final QueryProperties properties;
    public IncidentController(IncidentRepository incidents,QueryProperties properties) {this.incidents=incidents;this.properties=properties;}
    @GetMapping public List<Incident> list(@RequestParam(required=false) Integer limit,@RequestParam(defaultValue="0") int offset) {
        int size=limit==null?properties.defaultLimit():limit;
        if(size<1 || size>properties.maxLimit() || offset<0) throw new ApiException(HttpStatus.BAD_REQUEST,"Invalid pagination");
        return incidents.list(size,offset);
    }
    @GetMapping("/{id}") public Incident find(@PathVariable UUID id) {
        return incidents.find(id).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"Incident not found"));
    }
}
