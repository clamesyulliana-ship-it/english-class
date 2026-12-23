package com.englishclass.web;

import com.englishclass.teaching.TeachingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Groups")
@SecurityRequirement(name = "bearer")
public class GroupController {

    private final TeachingService teaching;

    public GroupController(TeachingService teaching) {
        this.teaching = teaching;
    }

    @GetMapping("/groups")
    @Operation(summary = "List groups")
    List<Map<String, Object>> groups() {
        return teaching.listGroups();
    }

    @PostMapping("/groups")
    @Operation(summary = "Create a group", description = "INDIVIDUAL allows one student. GROUP shares the session and charges each participation.")
    Map<String, Object> createGroup(@RequestBody ApiRequests.GroupRequest request) {
        return teaching.createGroup(request.name(), request.modality(), request.capacity(), request.timezone(), request.meetingUrl(), request.sharedNotice(), request.privateNotes());
    }

    @GetMapping("/groups/{id}")
    @Operation(summary = "View a group")
    Map<String, Object> group(@PathVariable UUID id) {
        return teaching.getGroup(id);
    }

    @PatchMapping("/groups/{id}")
    @Operation(summary = "Update a group", description = "Changing capacity does not rewrite sessions that already exist. Each session keeps its own capacity.")
    Map<String, Object> patchGroup(@PathVariable UUID id, @RequestBody ApiRequests.GroupPatch request) {
        return teaching.patchGroup(id, request.version(), request.name(), request.capacity(), request.timezone(), request.meetingUrl(), request.sharedNotice(), request.privateNotes(), request.active());
    }

    @GetMapping("/groups/{id}/enrollments")
    @Operation(summary = "List group enrollments")
    List<Map<String, Object>> enrollments(@PathVariable UUID id) {
        return teaching.listEnrollments(id);
    }

    @PostMapping("/groups/{id}/enrollments")
    @Operation(summary = "Enroll a student", description = "Each student has their own rate. Capacity counts enrollments that overlap.")
    Map<String, Object> enroll(@PathVariable UUID id, @RequestBody ApiRequests.EnrollmentRequest request) {
        return teaching.enroll(id, request.studentId(), request.validFrom(), request.validTo(), request.hourlyRate(), request.currency());
    }

    @PatchMapping("/enrollments/{id}")
    @Operation(summary = "Pause or end an enrollment", description = "It does not cancel future classes by itself. Those classes are marked for review.")
    Map<String, Object> patchEnrollment(@PathVariable UUID id, @RequestBody ApiRequests.EnrollmentPatch request) {
        return teaching.patchEnrollment(id, request.version(), request.status(), request.validTo(), request.privateNotes());
    }

    @GetMapping("/enrollments/{id}/rates")
    @Operation(summary = "View rate history")
    List<Map<String, Object>> rates(@PathVariable UUID id) {
        return teaching.listRates(id);
    }

    @PostMapping("/enrollments/{id}/rates")
    @Operation(summary = "Change the rate from a date", description = "Closes the previous period. Charges that were already issued keep the original amount.")
    Map<String, Object> addRate(@PathVariable UUID id, @RequestBody ApiRequests.RateRequest request) {
        return teaching.addRate(id, request.version(), request.validFrom(), request.hourlyRate(), request.currency());
    }
}
