package com.example.grader_worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class GraderWorkerApplication {

  @MockitoBean
  private KubernetesClient kubernetesClient;

  public static void main(String[] args) {
    SpringApplication.run(GraderWorkerApplication.class, args);
  }

}
