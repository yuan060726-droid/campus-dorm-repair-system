package edu.campus.repair.repair;

import edu.campus.repair.auth.AppUser;
import edu.campus.repair.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController @RequestMapping("/api")
public class RepairController {
    private final RepairService service;
    public RepairController(RepairService service) { this.service=service; }
    private AppUser user(Authentication auth) { return (AppUser) auth.getPrincipal(); }

    @PostMapping("/repairs") @PreAuthorize("hasAuthority('repair:create')")
    public ApiResponse<Long> create(Authentication auth,@Valid @RequestBody RepairDtos.CreateRequest req) {
        return ApiResponse.ok("报修已提交",service.create(user(auth),req));
    }
    @GetMapping("/repairs") @PreAuthorize("hasAnyAuthority('repair:read:own','repair:review')")
    public ApiResponse<Map<String,Object>> page(Authentication auth,@RequestParam(required=false) String status,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size) {
        return ApiResponse.ok(service.page(user(auth),status,page,size));
    }
    @PostMapping("/repairs/{id}/review") @PreAuthorize("hasAuthority('repair:review')")
    public ApiResponse<Void> review(@PathVariable long id,@Valid @RequestBody RepairDtos.ReviewRequest req) {
        service.review(id,req); return ApiResponse.ok(null);
    }
    @PostMapping("/repairs/{id}/assign") @PreAuthorize("hasAuthority('work-order:assign')")
    public ApiResponse<Void> assign(@PathVariable long id,@Valid @RequestBody RepairDtos.AssignRequest req) {
        service.assign(id,req); return ApiResponse.ok("已派单",null);
    }
    @GetMapping("/work-orders/mine") @PreAuthorize("hasAuthority('work-order:read:assigned')")
    public ApiResponse<?> mine(Authentication auth) { return ApiResponse.ok(service.myWorkOrders(user(auth).id())); }
    @PatchMapping("/work-orders/{id}/progress") @PreAuthorize("hasAuthority('work-order:update')")
    public ApiResponse<Void> progress(Authentication auth,@PathVariable long id,@Valid @RequestBody RepairDtos.ProgressRequest req) {
        service.progress(user(auth),id,req); return ApiResponse.ok("工单状态已更新",null);
    }
    @PostMapping("/repairs/{id}/confirm") @PreAuthorize("hasAuthority('repair:confirm')")
    public ApiResponse<Void> confirm(Authentication auth,@PathVariable long id) {
        service.confirm(user(auth),id); return ApiResponse.ok("已确认",null);
    }
    @PostMapping("/repairs/{id}/feedback") @PreAuthorize("hasAuthority('repair:feedback')")
    public ApiResponse<Void> feedback(Authentication auth,@PathVariable long id,@Valid @RequestBody RepairDtos.FeedbackRequest req) {
        service.feedback(user(auth),id,req); return ApiResponse.ok("评价已提交",null);
    }
}
