package com.example.approvalflow.service;

import com.example.approvalflow.dto.ActorActionDto;
import com.example.approvalflow.dto.CreateRequestDto;
import com.example.approvalflow.dto.RequestDecisionDto;
import com.example.approvalflow.dto.RequestResponseDto;
import com.example.approvalflow.dto.SubmitRequestDto;
import com.example.approvalflow.dto.UpdateRequestDto;
import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ConflictException;
import com.example.approvalflow.exception.ForbiddenOperationException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.model.ApprovalRequest.Decision;
import com.example.approvalflow.model.ApprovalRequest.DecisionActor;
import com.example.approvalflow.model.ApprovalRequest.HistoryEntry;
import com.example.approvalflow.model.ApprovalRequest.SlaInfo;
import com.example.approvalflow.model.ApprovalRequest.UserSnapshot;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class RequestService {

    private static final int MAX_ACTIVE_REQUESTS_PER_USER = 1;
    private static final Map<RequestPriority, Duration> SLA_DURATIONS = Map.of(
            RequestPriority.CRITICAL, Duration.ofHours(8),
            RequestPriority.HIGH, Duration.ofHours(24),
            RequestPriority.MEDIUM, Duration.ofHours(48),
            RequestPriority.LOW, Duration.ofHours(72)
    );

    private final RequestRepository requestRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final RequestNumberService requestNumberService;
    private final MongoTemplate mongoTemplate;

    public RequestService(
            RequestRepository requestRepository,
            UserRepository userRepository,
            UserService userService,
            RequestNumberService requestNumberService,
            MongoTemplate mongoTemplate) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.requestNumberService = requestNumberService;
        this.mongoTemplate = mongoTemplate;
    }

    public RequestResponseDto create(CreateRequestDto dto) {
        User creator = userService.findActiveUserOrThrow(dto.createdByUserId(), "Creator");
        Instant now = Instant.now();

        ApprovalRequest request = new ApprovalRequest();
        request.setRequestNo(requestNumberService.next());
        request.setTitle(dto.title().trim());
        request.setDescription(dto.description().trim());
        request.setCategory(dto.category());
        request.setPriority(dto.priority());
        request.setStatus(RequestStatus.DRAFT);
        request.setCreatedBy(new UserSnapshot(creator.getId(), creator.getName()));
        request.setArchived(false);
        request.setDeleted(false);
        request.setCreatedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(0);
        request.getHistory().add(new HistoryEntry(
                "CREATED",
                null,
                RequestStatus.DRAFT,
                toActor(creator),
                null,
                now
        ));

        return toDto(requestRepository.save(request));
    }

    public List<RequestResponseDto> getAll(
            RequestStatus status,
            RequestCategory category,
            RequestPriority priority,
            Boolean archived,
            Integer page,
            Integer size) {
        Query query = new Query(Criteria.where("deleted").is(false));
        if (status != null) {
            query.addCriteria(Criteria.where("status").is(status));
        }
        if (category != null) {
            query.addCriteria(Criteria.where("category").is(category));
        }
        if (priority != null) {
            query.addCriteria(Criteria.where("priority").is(priority));
        }
        if (archived != null) {
            query.addCriteria(Criteria.where("archived").is(archived));
        }
        query.with(Sort.by(Sort.Direction.DESC, "createdAt"));

        if (page != null || size != null) {
            int p = page != null ? Math.max(0, page) : 0;
            int s = size != null ? Math.min(Math.max(1, size), 100) : 20;
            query.with(PageRequest.of(p, s));
        }

        return mongoTemplate.find(query, ApprovalRequest.class).stream()
                .map(this::toDto)
                .toList();
    }

    public RequestResponseDto getById(String id) {
        return toDto(findActiveRequestOrThrow(id));
    }

    public List<RequestResponseDto> getByUser(String userId) {
        userService.findUserOrThrow(userId);
        return requestRepository.findByCreatedByUserIdAndDeletedFalse(userId).stream()
                .map(this::toDto)
                .toList();
    }

    public RequestResponseDto updateDraft(String id, UpdateRequestDto dto) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new ConflictException("Only DRAFT requests can be edited");
        }
        if (dto.actorUserId() != null && !dto.actorUserId().isBlank()) {
            User actor = userService.findActiveUserOrThrow(dto.actorUserId(), "Actor");
            if (actor.getRole() != Role.ADMIN && !actor.getId().equals(request.getCreatedBy().getUserId())) {
                throw new ForbiddenOperationException("Only the creator or an ADMIN can edit this draft");
            }
        }

        request.setTitle(dto.title().trim());
        request.setDescription(dto.description().trim());
        request.setCategory(dto.category());
        request.setPriority(dto.priority());
        request.setUpdatedAt(Instant.now());
        request.setVersion(request.getVersion() + 1);
        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto softDelete(String id, String actorUserId) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new ConflictException("Only DRAFT requests can be deleted");
        }
        if (actorUserId != null && !actorUserId.isBlank()) {
            User actor = userService.findActiveUserOrThrow(actorUserId, "Actor");
            if (actor.getRole() != Role.ADMIN && !actor.getId().equals(request.getCreatedBy().getUserId())) {
                throw new ForbiddenOperationException("Only the creator or an ADMIN can delete this draft");
            }
        }

        Instant now = Instant.now();
        request.setDeleted(true);
        request.setDeletedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto submit(String id, SubmitRequestDto dto) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        if (request.getStatus() != RequestStatus.DRAFT) {
            throw new ConflictException("Only DRAFT requests can be submitted");
        }

        User creator = userService.findActiveUserOrThrow(request.getCreatedBy().getUserId(), "Creator");
        if (dto != null && dto.submittedByUserId() != null && !dto.submittedByUserId().isBlank()) {
            User actor = userService.findActiveUserOrThrow(dto.submittedByUserId(), "Actor");
            if (actor.getRole() != Role.ADMIN && !actor.getId().equals(creator.getId())) {
                throw new ForbiddenOperationException("Only the request creator can submit this draft");
            }
        }

        if (creator.getActiveRequestCount() >= MAX_ACTIVE_REQUESTS_PER_USER) {
            throw new ConflictException("User already has the maximum number of active requests ("
                    + MAX_ACTIVE_REQUESTS_PER_USER + ")");
        }

        User reviewer = resolveReviewer(dto != null ? dto.reviewerUserId() : null);
        Instant now = Instant.now();
        Duration slaDuration = SLA_DURATIONS.getOrDefault(request.getPriority(), Duration.ofHours(48));

        request.setStatus(RequestStatus.PENDING);
        request.setSubmittedAt(now);
        request.setAssignedReviewer(new UserSnapshot(reviewer.getId(), reviewer.getName()));
        request.setSla(new SlaInfo(now.plus(slaDuration), false, null));
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                "SUBMITTED",
                RequestStatus.DRAFT,
                RequestStatus.PENDING,
                toActor(creator),
                null,
                now
        ));

        creator.setActiveRequestCount(creator.getActiveRequestCount() + 1);
        creator.setUpdatedAt(now);
        userRepository.save(creator);

        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto approve(String id, RequestDecisionDto dto) {
        return decide(id, dto, true);
    }

    public RequestResponseDto reject(String id, RequestDecisionDto dto) {
        if (dto.reason() == null || dto.reason().isBlank()) {
            throw new BadRequestException("Rejection reason is required");
        }
        return decide(id, dto, false);
    }

    public RequestResponseDto escalate(String id, ActorActionDto dto) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only PENDING requests can be escalated");
        }

        Instant now = Instant.now();
        if (request.getSla() == null) {
            request.setSla(new SlaInfo(now, true, now));
        } else {
            request.getSla().setBreached(true);
            request.getSla().setBreachedAt(now);
        }

        DecisionActor actor = new DecisionActor(null, "System", "SYSTEM");
        if (dto != null && dto.actorUserId() != null && !dto.actorUserId().isBlank()) {
            User admin = userService.findActiveUserOrThrow(dto.actorUserId(), "Actor");
            if (admin.getRole() != Role.ADMIN) {
                throw new ForbiddenOperationException("Only ADMIN or SYSTEM can escalate requests");
            }
            actor = toActor(admin);
        }

        String remarks = (dto != null && dto.remarks() != null && !dto.remarks().isBlank())
                ? dto.remarks().trim()
                : "SLA exceeded";

        request.setStatus(RequestStatus.ESCALATED);
        request.setEscalatedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                "ESCALATED",
                RequestStatus.PENDING,
                RequestStatus.ESCALATED,
                actor,
                remarks,
                now
        ));

        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto close(String id, ActorActionDto dto) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        RequestStatus currentStatus = request.getStatus();
        if (currentStatus != RequestStatus.APPROVED && currentStatus != RequestStatus.REJECTED) {
            throw new ConflictException("Only APPROVED or REJECTED requests can be closed");
        }

        DecisionActor actor = resolveAdminOrSystemActor(dto, "Only ADMIN can close requests");
        Instant now = Instant.now();
        String remarks = (dto != null && dto.remarks() != null && !dto.remarks().isBlank())
                ? dto.remarks().trim()
                : null;

        request.setStatus(RequestStatus.CLOSED);
        request.setClosedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                "CLOSED",
                currentStatus,
                RequestStatus.CLOSED,
                actor,
                remarks,
                now
        ));

        return toDto(requestRepository.save(request));
    }

    public RequestResponseDto archive(String id, ActorActionDto dto) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        if (request.getStatus() != RequestStatus.CLOSED) {
            throw new ConflictException("Only CLOSED requests can be archived");
        }

        DecisionActor actor = resolveAdminOrSystemActor(dto, "Only ADMIN can archive requests");
        Instant now = Instant.now();
        String remarks = (dto != null && dto.remarks() != null && !dto.remarks().isBlank())
                ? dto.remarks().trim()
                : null;

        request.setArchived(true);
        request.setArchivedAt(now);
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                "ARCHIVED",
                RequestStatus.CLOSED,
                RequestStatus.CLOSED,
                actor,
                remarks,
                now
        ));

        return toDto(requestRepository.save(request));
    }

    private RequestResponseDto decide(String id, RequestDecisionDto dto, boolean approve) {
        ApprovalRequest request = findModifiableRequestOrThrow(id);
        RequestStatus fromStatus = request.getStatus();

        if (fromStatus != RequestStatus.PENDING && fromStatus != RequestStatus.ESCALATED) {
            throw new ConflictException("Only PENDING or ESCALATED requests can be decided");
        }

        User actor = userService.findActiveUserOrThrow(dto.reviewerUserId(), "Reviewer");
        validateDecisionAuthority(request, fromStatus, actor);

        RequestStatus toStatus = approve ? RequestStatus.APPROVED : RequestStatus.REJECTED;
        String outcome = toStatus.name();
        String reason = (dto.reason() != null && !dto.reason().isBlank()) ? dto.reason().trim() : null;
        Instant now = Instant.now();
        DecisionActor decisionActor = toActor(actor);

        request.setStatus(toStatus);
        request.setDecision(new Decision(outcome, decisionActor, reason, now));
        request.setUpdatedAt(now);
        request.setVersion(request.getVersion() + 1);
        request.getHistory().add(new HistoryEntry(
                outcome,
                fromStatus,
                toStatus,
                decisionActor,
                reason,
                now
        ));

        ApprovalRequest saved = requestRepository.save(request);
        decrementCreatorActiveCount(request.getCreatedBy(), now);
        return toDto(saved);
    }

    private void validateDecisionAuthority(ApprovalRequest request, RequestStatus status, User actor) {
        if (actor.getRole() == Role.USER) {
            throw new ForbiddenOperationException("Regular users cannot approve or reject requests");
        }
        if (status == RequestStatus.ESCALATED && actor.getRole() != Role.ADMIN) {
            throw new ForbiddenOperationException("Only an ADMIN can decide an ESCALATED request");
        }
        if (status == RequestStatus.PENDING) {
            if (actor.getRole() != Role.REVIEWER) {
                throw new ForbiddenOperationException("Only a REVIEWER can decide a PENDING request");
            }
            if (request.getAssignedReviewer() != null
                    && !actor.getId().equals(request.getAssignedReviewer().getUserId())) {
                throw new ForbiddenOperationException("Request is assigned to another reviewer");
            }
        }
    }

    private void decrementCreatorActiveCount(UserSnapshot creatorSnapshot, Instant now) {
        if (creatorSnapshot == null || creatorSnapshot.getUserId() == null) {
            return;
        }
        userRepository.findById(creatorSnapshot.getUserId()).ifPresent(creator -> {
            creator.setActiveRequestCount(Math.max(0, creator.getActiveRequestCount() - 1));
            creator.setUpdatedAt(now);
            userRepository.save(creator);
        });
    }

    private User resolveReviewer(String requestedReviewerId) {
        if (requestedReviewerId != null && !requestedReviewerId.isBlank()) {
            User reviewer = userService.findActiveUserOrThrow(requestedReviewerId, "Reviewer");
            if (reviewer.getRole() != Role.REVIEWER) {
                throw new BadRequestException("Assigned user must have the REVIEWER role");
            }
            return reviewer;
        }

        List<User> reviewers = userRepository.findByRoleAndActiveTrue(Role.REVIEWER);
        if (reviewers.isEmpty()) {
            throw new ConflictException("No active reviewers are available");
        }
        return reviewers.stream()
                .min(Comparator.comparingLong(r ->
                        requestRepository.countByAssignedReviewerUserIdAndStatusAndDeletedFalse(
                                r.getId(), RequestStatus.PENDING)))
                .orElseThrow();
    }

    private DecisionActor resolveAdminOrSystemActor(ActorActionDto dto, String errorMessage) {
        if (dto == null || dto.actorUserId() == null || dto.actorUserId().isBlank()) {
            return new DecisionActor(null, "System", "SYSTEM");
        }
        User actor = userService.findActiveUserOrThrow(dto.actorUserId(), "Actor");
        if (actor.getRole() != Role.ADMIN) {
            throw new ForbiddenOperationException(errorMessage);
        }
        return toActor(actor);
    }

    private ApprovalRequest findActiveRequestOrThrow(String id) {
        return requestRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found: " + id));
    }

    private ApprovalRequest findModifiableRequestOrThrow(String id) {
        ApprovalRequest request = findActiveRequestOrThrow(id);
        if (request.isArchived()) {
            throw new ConflictException("Archived requests are read-only");
        }
        return request;
    }

    private DecisionActor toActor(User user) {
        return new DecisionActor(user.getId(), user.getName(), user.getRole().name());
    }

    private RequestResponseDto toDto(ApprovalRequest request) {
        return new RequestResponseDto(
                request.getId(),
                request.getRequestNo(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getPriority(),
                request.getStatus(),
                request.getCreatedBy(),
                request.getAssignedReviewer(),
                request.getSubmittedAt(),
                request.getSla(),
                request.getEscalatedAt(),
                request.getDecision(),
                request.getClosedAt(),
                request.isArchived(),
                request.getArchivedAt(),
                request.isDeleted(),
                request.getDeletedAt(),
                request.getHistory(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                request.getVersion()
        );
    }
}
