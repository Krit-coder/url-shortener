package com.krit.urlshortener.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

@Configuration
public class LuaScriptConfig {

    @Bean
    @SuppressWarnings("rawtypes")
    public RedisScript<List> tokenBucketScript() {
        return RedisScript.of(new ClassPathResource("lua/token_bucket.lua"), List.class);
    }

    @Bean
    public RedisScript<Long> claimClicksScript() {
        return RedisScript.of(new ClassPathResource("lua/claim_clicks.lua"), Long.class);
    }
}
