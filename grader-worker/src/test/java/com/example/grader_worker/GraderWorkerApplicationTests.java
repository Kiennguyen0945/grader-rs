package com.example.grader_worker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.grader_worker.config.KubernetesJobService;

import io.fabric8.kubernetes.client.KubernetesClient;

@SpringBootTest
class GraderWorkerApplicationTests {

  @MockitoBean
  private KubernetesClient kubernetesClient;

  @MockitoBean
  private KubernetesJobService kubernetesJobService;

  @Test
  void contextLoads() {
  }

}
