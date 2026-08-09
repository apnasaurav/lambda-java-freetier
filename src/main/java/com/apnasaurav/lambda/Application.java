package com.apnasaurav.lambda;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point.
 *
 * <p>On AWS Lambda this class is not launched directly. The Lambda handler is
 * {@code com.amazonaws.serverless.proxy.spring.SpringDelegatingLambdaContainerHandler},
 * which boots this application once per container and then dispatches each
 * Function URL request into Spring MVC. The {@code MAIN_CLASS} environment
 * variable (set in {@code template.yaml}) points the adapter at this class.</p>
 *
 * <p>Running {@code main} locally starts an embedded Tomcat on port 8080, so the
 * exact same controllers can be exercised without deploying.</p>
 */
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
