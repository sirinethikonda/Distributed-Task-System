package com.example.distributedtask.service;

import com.example.distributedtask.entity.Job;
import com.example.distributedtask.repository.JobRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@ConditionalOnProperty(name = "app.mode", havingValue = "worker")
public class JobWorker implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(JobWorker.class);

    private final StringRedisTemplate redisTemplate;
    private final JobRepository jobRepository;
    private final ObjectMapper objectMapper;
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:noreply@example.com}")
    private String mailFrom;

    private volatile boolean running = true;

    public JobWorker(StringRedisTemplate redisTemplate, JobRepository jobRepository, ObjectMapper objectMapper, JavaMailSender mailSender) {
        this.redisTemplate = redisTemplate;
        this.jobRepository = jobRepository;
        this.objectMapper = objectMapper;
        this.mailSender = mailSender;
    }

    @Override
    public void run(String... args) {
        log.info("Starting Job Worker...");
        while (running) {
            try {
                // Determine queue processing order: strictly high_priority then default
                String jobId = redisTemplate.opsForList().leftPop("high_priority", 2, TimeUnit.SECONDS);
                
                if (jobId == null && running) {
                    jobId = redisTemplate.opsForList().leftPop("default", 2, TimeUnit.SECONDS);
                }

                if (jobId != null && running) {
                    processJob(jobId);
                }
            } catch (Exception e) {
                if (running) {
                    log.error("Error in worker loop", e);
                    try {
                        Thread.sleep(1000); // Backoff on error
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        log.info("Job Worker stopped.");
    }

    @PreDestroy
    public void stop() {
        log.info("Stopping Job Worker...");
        running = false;
    }

    private void processJob(String jobId) {
        Optional<Job> jobOpt = jobRepository.findById(jobId);
        if (jobOpt.isEmpty()) {
            log.warn("Job not found in DB: {}", jobId);
            return;
        }

        Job job = jobOpt.get();
        job.setStatus("processing");
        job.setAttempts(job.getAttempts() + 1);
        jobRepository.save(job);

        try {
            log.info("Processing job: {} type: {}", job.getId(), job.getType());
            
            Map<String, Object> result = new HashMap<>();

            if ("CSV_EXPORT".equals(job.getType())) {
                handleCsvExport(job, result);
            } else if ("EMAIL_SEND".equals(job.getType())) {
                handleEmailSend(job, result);
            } else {
                throw new IllegalArgumentException("Unknown job type: " + job.getType());
            }

            job.setStatus("completed");
            job.setResult(objectMapper.writeValueAsString(result));
            jobRepository.save(job);
            log.info("Job completed: {}", job.getId());

        } catch (Exception e) {
            log.error("Job failed: {}", job.getId(), e);
            handleFailure(job, e);
        }
    }

    private void handleCsvExport(Job job, Map<String, Object> result) throws IOException {
        JsonNode payload = objectMapper.readTree(job.getPayload());
        JsonNode data = payload.get("data");
        
        String filename = job.getId() + ".csv";
        // Use relative path for compatibility 
        String outputDir = "./output";
        File dir = new File(outputDir);
        if (!dir.exists()) {
             try {
                dir.mkdirs();
             } catch (Exception e) {
                 log.warn("Failed to create output directory: {}", e.getMessage());
             }
        }
        
        Path outputPath = Paths.get(outputDir, filename);
        
        try (FileWriter writer = new FileWriter(outputPath.toFile())) {
             if (data.isArray() && data.size() > 0) {
                 // Write Header
                 JsonNode first = data.get(0);
                 Iterator<String> fieldNames = first.fieldNames();
                 List<String> headers = new ArrayList<>();
                 while (fieldNames.hasNext()) {
                     headers.add(fieldNames.next());
                 }
                 writer.write(String.join(",", headers));
                 writer.write("\n");

                 // Write Rows
                 for (JsonNode row : data) {
                     List<String> values = new ArrayList<>();
                     for (String header : headers) {
                         JsonNode val = row.get(header);
                         values.add(val != null ? val.asText() : "");
                     }
                     writer.write(String.join(",", values));
                     writer.write("\n");
                 }
             }
        }
        
        result.put("filePath", outputPath.toAbsolutePath().toString());
    }

    private void handleEmailSend(Job job, Map<String, Object> result) throws JsonProcessingException {
        JsonNode payload = objectMapper.readTree(job.getPayload());
        String to = payload.get("to").asText();
        String subject = payload.get("subject").asText();
        String body = payload.get("body").asText();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        
        mailSender.send(message);
        
        result.put("messageId", UUID.randomUUID().toString()); 
    }

    private void handleFailure(Job job, Exception e) {
        if (job.getAttempts() >= 3) {
            job.setStatus("failed");
            job.setError(e.getMessage());
        } else {
             // Re-queue
             job.setStatus("pending");
             
             String queueName = "high".equalsIgnoreCase(job.getPriority()) ? "high_priority" : "default";
             redisTemplate.opsForList().leftPush(queueName, job.getId()); 
        }
        jobRepository.save(job);
    }
}
