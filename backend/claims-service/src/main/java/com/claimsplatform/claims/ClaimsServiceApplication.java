package com.claimsplatform.claims;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ClaimsServiceApplication {

    public static void main(String[] args) {
        // The PG JDBC driver sends the JVM zone on connect and PostgreSQL 17 rejects legacy
        // aliases such as Asia/Calcutta. Set UTC here so IDE launches and java -jar work too.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(ClaimsServiceApplication.class, args);
    }
}
