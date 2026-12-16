package com.cloudpulse.monitor;

import com.cloudpulse.common.ApiException;
import com.cloudpulse.common.PageResponse;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MonitorService {

    private final MonitorRepository repository;
    private final UrlSafetyValidator urlValidator;

    public MonitorService(MonitorRepository repository, UrlSafetyValidator urlValidator) {
        this.repository = repository;
        this.urlValidator = urlValidator;
    }

    @Transactional(readOnly = true)
    public PageResponse<MonitorResponse> list(UUID userId, Monitor.Status status, String search, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        String term = search == null ? "" : search.trim();

        Page<Monitor> result = status == null
                ? repository.findByUserIdAndNameContainingIgnoreCase(userId, term, pageable)
                : repository.findByUserIdAndStatusAndNameContainingIgnoreCase(userId, status, term, pageable);
        return PageResponse.of(result, MonitorResponse::from);
    }

    @Transactional
    public MonitorResponse create(UUID userId, MonitorRequest request) {
        String url = request.url().trim();
        urlValidator.validate(url);
        Monitor monitor = new Monitor(userId, request.name().trim(), url, request.methodOrDefault(),
                request.expectedStatusOrDefault(), request.intervalOrDefault(), request.timeoutOrDefault());
        return MonitorResponse.from(repository.save(monitor));
    }

    @Transactional(readOnly = true)
    public MonitorResponse get(UUID userId, UUID id) {
        return MonitorResponse.from(findOwned(userId, id));
    }

    @Transactional
    public MonitorResponse update(UUID userId, UUID id, MonitorRequest request) {
        Monitor monitor = findOwned(userId, id);
        String url = request.url().trim();
        urlValidator.validate(url);

        boolean urlChanged = !monitor.getUrl().equals(url);
        monitor.updateConfig(request.name().trim(), url, request.methodOrDefault(),
                request.expectedStatusOrDefault(), request.intervalOrDefault(), request.timeoutOrDefault());
        if (urlChanged && monitor.getStatus() != Monitor.Status.PAUSED) {
            monitor.restartChecking(); // a new address means old results no longer apply
        }
        // No save() call: inside a transaction, JPA writes changes to managed entities automatically.
        return MonitorResponse.from(monitor);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        repository.delete(findOwned(userId, id));
    }

    @Transactional
    public MonitorResponse pause(UUID userId, UUID id) {
        Monitor monitor = findOwned(userId, id);
        monitor.pause();
        return MonitorResponse.from(monitor);
    }

    @Transactional
    public MonitorResponse resume(UUID userId, UUID id) {
        Monitor monitor = findOwned(userId, id);
        monitor.resume();
        return MonitorResponse.from(monitor);
    }

    /** Someone else's monitor looks exactly like a missing one (404), so we do not reveal it exists. */
    private Monitor findOwned(UUID userId, UUID id) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("Monitor not found"));
    }
}
