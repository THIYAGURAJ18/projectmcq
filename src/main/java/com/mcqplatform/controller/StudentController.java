package com.mcqplatform.controller;

import com.mcqplatform.dto.StudentAnalyticsResponse;
import com.mcqplatform.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class StudentController {

    private final UserService userService;

    @GetMapping("/{identifier}/analytics")
    public ResponseEntity<StudentAnalyticsResponse> getStudentAnalytics(@PathVariable String identifier) {
        StudentAnalyticsResponse response = userService.getStudentAnalytics(identifier);
        return ResponseEntity.ok(response);
    }
}
