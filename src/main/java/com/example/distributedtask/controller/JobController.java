package com.example.distributedtask.controller;

import com.example.distributedtask.dto.JobRequest;
import com.example.distributedtask.entity.Job;
import com.example.distributedtask.repository.JobRepository;
import com.example.distributedtask.service.JobProducer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/jobs")
public class JobController {

    private final JobRepository jobRepository;
    private final JobProducer jobProducer;
    private final ObjectMapper objectMapper;

    public JobController(JobRepository jobRepository, JobProducer jobProducer, ObjectMapper objectMapper) {
        this.jobRepository = jobRepository;
        this.jobProducer = jobProducer;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> createJob(@RequestBody JobRequest request) {
        try {
            Job job = new Job();
            job.setId(UUID.randomUUID().toString());
            job.setType(request.getType());
            // Safe handling of priority with default
            job.setPriority(request.getPriority() != null ? request.getPriority() : "default");
            job.setStatus("pending");
            
            // Handle payload conversion strictly
            if (request.getPayload() != null) {
                job.setPayload(objectMapper.writeValueAsString(request.getPayload()));
            } else {
                job.setPayload("{}");
            }
            
            jobRepository.save(job);
            
            // Enqueue
            jobProducer.enqueueJob(job.getId(), job.getPriority());

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Collections.singletonMap("jobId", job.getId()));
        } catch (JsonProcessingException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<Job> getJob(@PathVariable String id) {
        return jobRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
