package com.example.approvalflow.service;

import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.repository.RequestRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.time.ZoneOffset;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Generates concurrency-safe sequential REQ-YYYY-NNNNNN identifiers without needing a third collection.
 */
@Service
public class RequestNumberService {

    private static final Pattern REQUEST_NO_PATTERN = Pattern.compile("^REQ-(\\d{4})-(\\d+)$");

    private final MongoTemplate mongoTemplate;
    private final RequestRepository requestRepository;
    private final ConcurrentHashMap<Integer, AtomicInteger> yearlySequences = new ConcurrentHashMap<>();

    public RequestNumberService(MongoTemplate mongoTemplate, RequestRepository requestRepository) {
        this.mongoTemplate = mongoTemplate;
        this.requestRepository = requestRepository;
    }

    public String next() {
        int currentYear = Year.now(ZoneOffset.UTC).getValue();
        AtomicInteger counter = yearlySequences.computeIfAbsent(currentYear, this::initSequenceForYear);

        while (true) {
            int seq = counter.incrementAndGet();
            String candidate = String.format("REQ-%d-%06d", currentYear, seq);
            if (!requestRepository.existsByRequestNo(candidate)) {
                return candidate;
            }
        }
    }

    private AtomicInteger initSequenceForYear(int year) {
        String prefix = "REQ-" + year + "-";
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "requestNo"));
        int max = mongoTemplate.find(query, ApprovalRequest.class).stream()
                .map(ApprovalRequest::getRequestNo)
                .filter(no -> no != null && no.startsWith(prefix))
                .mapToInt(no -> {
                    Matcher matcher = REQUEST_NO_PATTERN.matcher(no);
                    return matcher.matches() ? Integer.parseInt(matcher.group(2)) : 0;
                })
                .max()
                .orElse(0);
        return new AtomicInteger(max);
    }
}
