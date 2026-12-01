package com.klasifika.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Spec 009, T2: activa @Scheduled, que usa el canal en directo para el latido cada 25 s. */
@Configuration
@EnableScheduling
public class DirectoConfig {
}
