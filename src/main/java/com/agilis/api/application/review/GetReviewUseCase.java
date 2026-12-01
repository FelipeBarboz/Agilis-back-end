package com.agilis.api.application.review;

import com.agilis.api.domain.review.Review;
import com.agilis.api.domain.review.ReviewRepository;
import com.agilis.api.domain.user.User;
import com.agilis.api.domain.user.UserRepository;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GetReviewUseCase {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;

    public GetReviewUseCase(ReviewRepository reviewRepository) {
        this(reviewRepository, null);
    }

    public GetReviewUseCase(ReviewRepository reviewRepository, UserRepository userRepository) {
        this.reviewRepository = reviewRepository;
        this.userRepository   = userRepository;
    }

    public Output executeByBooking(String bookingId) {
        Map<UUID, String> nameCache = new HashMap<>();
        return reviewRepository.findByBookingId(UUID.fromString(bookingId))
                .map(r -> toOutput(r, nameCache))
                .orElseThrow(() -> new IllegalArgumentException("Review not found."));
    }

    public List<Output> executeByReviewed(String reviewedId) {
        Map<UUID, String> nameCache = new HashMap<>();
        return reviewRepository.findAllByReviewedId(UUID.fromString(reviewedId))
                .stream()
                .map(r -> toOutput(r, nameCache))
                .toList();
    }

    private Output toOutput(Review review, Map<UUID, String> nameCache) {
        String reviewerName = resolveReviewerName(review.getReviewerId(), nameCache);
        return new Output(
                review.getId().toString(),
                review.getBookingId().toString(),
                review.getReviewerId().toString(),
                reviewerName,
                review.getReviewedId().toString(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt()
        );
    }

    private String resolveReviewerName(UUID reviewerId, Map<UUID, String> nameCache) {
        if (userRepository == null) {
            return null;
        }
        return nameCache.computeIfAbsent(reviewerId, id ->
                userRepository.findById(id)
                        .map(User::getName)
                        .orElse("Cliente")
        );
    }

    @Schema(name = "GetReviewOutput")
    public record Output(
            String reviewId,
            String bookingId,
            String reviewerId,
            String reviewerName,
            String reviewedId,
            int rating,
            String comment,
            LocalDateTime createdAt
    ) {}
}