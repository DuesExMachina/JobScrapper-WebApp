package com.JobScrapper.AIService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ai")
public class AiServiceController {
    @PostMapping("/resume/upload")
    public ResponseEntity<String> uploadResume(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok("Resume uploaded successfully");
    }

    @PostMapping("/resume/parse")
    public ResponseEntity<String> parseResume() {
        return ResponseEntity.ok("Resume parsed successfully");
    }

    @GetMapping("/resume/{userId}")
    public ResponseEntity<String> getResume(@PathVariable("userId") String userId) {
        return ResponseEntity.ok("Resume for user " + userId + " retrieved successfully");
    }

    @PutMapping("/resume")
    public ResponseEntity<String> updateResume() {
        return ResponseEntity.ok("Resume updated successfully");
    }

    @DeleteMapping("/resume")
    public ResponseEntity<String> deleteResume() {
        return ResponseEntity.ok("Resume deleted successfully");
    }
}
