package com.example.distributedtask.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class JobProducer {

    private final StringRedisTemplate redisTemplate;

    public JobProducer(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void enqueueJob(String jobId, String priority) {
        // Normalize priority
        String queueName = "high".equalsIgnoreCase(priority) ? "high_priority" : "default";
        redisTemplate.opsForList().leftPush(queueName, jobId);
    }
}
