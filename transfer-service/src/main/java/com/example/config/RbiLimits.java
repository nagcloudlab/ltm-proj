package com.example.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Setter 
@Getter 
@Component 
@ConfigurationProperties(prefix = "rbi.upi.limits")
public class RbiLimits {

    /** Off by default: no min/max check and no fee unless rbi.upi.limits.enabled=true. */
    private boolean enabled;
    private double minimum;
    private double maximum;
    private double fee;
    
}