package com.example.grader_worker.config;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

import org.hibernate.query.sqm.tree.expression.SqmJsonNullBehavior;
import org.springframework.stereotype.Service;

import io.fabric8.kubernetes.api.model.ConfigMapBuilder;
import io.fabric8.kubernetes.api.model.ContainerStateTerminated;
import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.DeletionPropagation;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.Quantity;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import jakarta.annotation.PostConstruct;

import com.example.grader_worker.grading.GradingException;
import com.example.grader_worker.model.GradingResultResponse;
import com.example.grader_worker.submission.Submission;

import tools.jackson.databind.ObjectMapper;

import io.fabric8.kubernetes.api.model.networking.v1.NetworkPolicyBuilder;


@Service
public class KubernetesJobService {

    private final KubernetesClient client;

    public KubernetesJobService(KubernetesClient client) {
        this.client = client;
    }

    @PostConstruct
    public void initNetworkPolicy() {
        client.network().v1().networkPolicies().inNamespace("grader").resource(
                new NetworkPolicyBuilder()
                    .withNewMetadata()
                        .withName("deny-all-grader-traffic")
                    .endMetadata()
                    .withNewSpec()
                        .withNewPodSelector()
                            .addToMatchLabels("role", "student-grader")
                        .endPodSelector()
                        // Specifying both Ingress and Egress with empty rules = deny ALL traffic
                        .withPolicyTypes("Ingress", "Egress")
                    .endSpec()
                    .build()
            ).serverSideApply();
    }

    public GradingResultResponse createJob(
        Long submissionId,
        Long gradingRunId,
        String requestJson) {

            String jobName = "grading-" + submissionId + "-" + gradingRunId;
            String configMapName = jobName + "-input";
            ObjectMapper objectMapper = new ObjectMapper();
            try {
            cleanUpConfigMapAndJob(jobName, configMapName);
            client.configMaps()
            .inNamespace("grader")
            .resource(new ConfigMapBuilder()
                .withNewMetadata()
                    .withName(configMapName)
                    .addToLabels("app", "grader-job")
                .endMetadata()
                .addToData("request.json", requestJson)
                .build())
            .create();

            client.batch()
                .v1()
                .jobs()
                .inNamespace("grader")
                .resource(new JobBuilder()
                    .withNewMetadata()
                        .withName(jobName)
                    .endMetadata()
                    .withNewSpec()
                        .withBackoffLimit(0)
                        .withActiveDeadlineSeconds(30L)
                        .withTtlSecondsAfterFinished(300)    // Auto-delete Job & Pod 5 mins after finishing
                        .withNewTemplate()
                            .withNewMetadata()
                                .addToLabels("role", "student-grader")
                            .endMetadata()
                        .withNewSpec()
                            .withRestartPolicy("Never")
                            // 1. Pod-level SecurityContext: Enforce non-root execution
                            .withNewSecurityContext()
                                .withRunAsNonRoot(true)
                                .withRunAsUser(1000L)
                                .withRunAsGroup(1000L)
                                .withFsGroup(1000L)
                            .endSecurityContext()
                            .addNewContainer()
                                .withName("grader")
                                .withImage("grader-runner:dev")
                                // 2. Container-level SecurityContext: Read-only root + drop all capabilities
                                .withNewSecurityContext()
                                    .withReadOnlyRootFilesystem(true)
                                    .withAllowPrivilegeEscalation(false)
                                    .withNewCapabilities()
                                        .addToDrop("ALL")
                                    .endCapabilities()
                                .endSecurityContext()
                                // 3. Resources: CPU, RAM, and 100Mi Ephemeral Storage
                                .withNewResources()
                                    .addToRequests("cpu", new Quantity("500m"))
                                    .addToLimits("cpu", new Quantity("1000m"))
                                    .addToRequests("memory", new Quantity("512Mi"))
                                    .addToLimits("memory", new Quantity("512Mi"))
                                    .addToRequests("ephemeral-storage", new Quantity("100Mi"))
                                    .addToLimits("ephemeral-storage", new Quantity("100Mi"))
                                .endResources()
                                .addNewVolumeMount()
                                    .withName("grading-input")
                                    .withMountPath("/input")
                                    .withReadOnly()
                                .endVolumeMount()
                                // Writable scratch space capped at 50Mi (inside the 100Mi container limit)
                                .addNewVolumeMount()
                                    .withName("tmp-dir")
                                    .withMountPath("/tmp")
                                .endVolumeMount()
                            .endContainer()
                            .addNewVolume()
                                .withName("grading-input")
                                .withNewConfigMap()
                                    .withName(configMapName)
                                .endConfigMap()
                            .endVolume()
                            .addNewVolume()
                                .withName("tmp-dir")
                                .withNewEmptyDir()
                                    .withMedium("Memory")
                                    .withSizeLimit(new Quantity("50Mi"))
                                .endEmptyDir()
                            .endVolume()
                        .endSpec()
                    .endTemplate()
                    .endSpec()
                    .build())
                .create();
            
            Job completedJob = client.batch()
                                .v1()
                                .jobs()
                                .inNamespace("grader")
                                .withName(jobName)
                                .waitUntilCondition(job -> {
                                    if (job == null || job.getStatus() == null || job.getStatus().getConditions() == null) {
                                        return false;
                                    }
                                    return job.getStatus().getConditions().stream()
                                    .anyMatch(c -> ("Complete".equals(c.getType()) || "Failed".equals(c.getType()))
                                                && "True".equals(c.getStatus()));
                                }, 2, TimeUnit.MINUTES);

            Pod pod = client.pods()
                            .inNamespace("grader")
                            .withLabel("job-name", jobName)
                            .list()
                            .getItems()
                            .stream()
                            .findFirst()
                            .orElseThrow(() -> new RuntimeException("Pod not found: " + jobName));

            ContainerStatus containerStatus = pod.getStatus()
                                .getContainerStatuses()
                                .stream()
                                .filter(status -> "grader".equals(status.getName()))
                                .findFirst()
                                .orElseThrow(() -> new RuntimeException("Grader container status not found."));
            ContainerStateTerminated terminated = containerStatus.getState()
                                .getTerminated();
            boolean timedOut = completedJob.getStatus() != null
            && completedJob.getStatus().getConditions() != null
            && completedJob.getStatus().getConditions().stream()
                .anyMatch(c -> "Failed".equals(c.getType())
                    && "True".equals(c.getStatus())
                    && "DeadlineExceeded".equals(c.getReason()));

            if (timedOut) {
                throw new GradingException(Submission.Status.TIME_LIMIT_EXCEEDED, "Grading job failed: Time Limit Exceeded.");
            }

            if (terminated != null && "OOMKilled".equals(terminated.getReason())) {
                throw new GradingException(Submission.Status.MEMORY_LIMIT_EXCEEDED, "Grading job failed: Out of Memory.");
            }
        
            
            String output = client.pods()
                .inNamespace("grader")
                .withName(pod.getMetadata().getName())
                .inContainer("grader")
                .getLog();
            // Use completedJob to verify it actually succeeded before parsing JSON


            boolean succeeded = completedJob.getStatus() != null
                && completedJob.getStatus().getSucceeded() != null
                && completedJob.getStatus().getSucceeded() > 0;
            
            if (!succeeded) {
                throw new RuntimeException("Grading job failed (" + jobName + "). Logs:\n" + output);
            }

            return objectMapper.readValue(output.trim(), GradingResultResponse.class);

            
            } 
            finally {
                cleanUpConfigMapAndJob(jobName, configMapName);
            }
        }
    
    private void cleanUpConfigMapAndJob(String jobName, String configMapName) {
        client.batch()
                .v1()
                .jobs()
                .inNamespace("grader")
                    .withName(jobName)
                    .withPropagationPolicy(DeletionPropagation.BACKGROUND)
                    .delete();
        client.configMaps().inNamespace("grader").withName(configMapName).delete();

        client.batch().v1().jobs()
            .inNamespace("grader")
            .withName(jobName)
            .waitUntilCondition(Objects::isNull, 5, TimeUnit.SECONDS);

        }
}
