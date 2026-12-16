package com.cloudpulse.monitor;

import com.cloudpulse.common.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitors")
public class MonitorController {

    private final MonitorService service;

    public MonitorController(MonitorService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<MonitorResponse> list(@AuthenticationPrincipal Jwt jwt,
                                              @RequestParam(required = false) Monitor.Status status,
                                              @RequestParam(defaultValue = "") String search,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return service.list(userId(jwt), status, search, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MonitorResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MonitorRequest request) {
        return service.create(userId(jwt), request);
    }

    @GetMapping("/{id}")
    public MonitorResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(userId(jwt), id);
    }

    @PutMapping("/{id}")
    public MonitorResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                  @Valid @RequestBody MonitorRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    @PostMapping("/{id}/pause")
    public MonitorResponse pause(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.pause(userId(jwt), id);
    }

    @PostMapping("/{id}/resume")
    public MonitorResponse resume(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.resume(userId(jwt), id);
    }

    /** The user id always comes from the verified token, never from the request. */
    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
