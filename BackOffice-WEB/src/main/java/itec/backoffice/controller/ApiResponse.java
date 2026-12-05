package itec.backoffice.controller;

import java.util.List;

/** Response envelope expected by the frontend (types/ApiResponse.ts). */
public record ApiResponse<T>(Meta meta, T data, List<String> errors) {

    public record Meta(String method, String operation) {
    }

    public static <T> ApiResponse<T> ok(String method, String operation, T data) {
        return new ApiResponse<>(new Meta(method, operation), data, List.of());
    }

    public static <T> ApiResponse<T> error(String method, String message) {
        return new ApiResponse<>(new Meta(method, message), null, List.of(message));
    }
}
