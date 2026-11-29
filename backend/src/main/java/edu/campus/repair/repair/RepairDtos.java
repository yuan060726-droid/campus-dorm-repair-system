package edu.campus.repair.repair;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class RepairDtos {
    private RepairDtos() {}
    public record CreateRequest(@NotBlank @Size(max=80) String building, @NotBlank @Size(max=30) String room,
        @NotBlank @Size(max=40) String category, @NotBlank @Size(max=1000) String description,
        @NotBlank String urgency) {}
    public record ReviewRequest(@NotBlank String decision, @Size(max=500) String note) {}
    public record AssignRequest(@Min(1) long technicianId) {}
    public record ProgressRequest(@NotBlank String status, @Size(max=1000) String result) {}
    public record FeedbackRequest(@Min(1) @Max(5) int rating, @Size(max=500) String comment) {}
}
