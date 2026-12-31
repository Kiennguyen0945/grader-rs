package com.example.grader_worker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import io.fabric8.kubernetes.client.KubernetesClient;

@SpringBootTest
class GraderWorkerApplicationTests {

  @MockitoBean
  private KubernetesClient kubernetesClient;

  @Test
  void contextLoads() {
  }

}
