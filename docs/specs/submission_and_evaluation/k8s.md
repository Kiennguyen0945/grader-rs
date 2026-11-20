## Goals

Implement k8s to my current project
500 words, 4 weeks. It is the limit not a suggestion
This spec is used to make the first implementation of k8s in my current project, it doesn't need to be perfect. It should be good enough for the first version

## Demo senarios

Scene 1:
When the submission and gradingRun are sent to the backend
- Create a job for the submission
- Return results

Scene 2:
When 10 submisison and gradingRun are sent at the same time
- Create 10 jobs for each submisison
- Grade
- Return results


## Why?

I am running untrusted code directly in docker container

## The flow

Backend sents Submisison and GradingRun -> RabbitMQ > My Grading Service -> k8s -> create job -> job creates a pod -> the pod runs code and returns in JSON format in stdout -> grading service saves to database
What is Deployment Pod:
Long-running -> grader worker waits for messages from RabbitMQ
grader-worker
What is a Job:
Short-lived -> run and deleted by k8s after finishing a job: 60 seconds
What is a Job Pod:
Short-lived -> created by job to complete a specific task


The existing GradingService will create the job because it receives the message from RabbitMQ first

Data is passed directly from the database -> job -> pod

Job receives source code through db ID

When a job failed to start, timemout, deleted -> Submisison Status = SYSTEM_ERROR



## How to add resource limit in the right way?


I think that the resource limit in grader runner job shouldn't use test limits to set
Because -> each assignment has multiple tests -> each test may have its own memory and resource limit


Policy:
512 Mi RAM 
No Internet Access



## How to reduce grading time?

My current code runs synchronusly -> create job -> wait for job to complete -> update the results
-> it is sluggish by all mean

I need something that can run beside the grader runner -> reading its output -> get the output and then terminate the job after getting the right output



## how to handle grading fail?



Cases:
- Failed to read json, receive invalid JSON format
- oomKilled

TIME_LIMIT_EXCEEDED -> Don't retry this request
MEMORY_LIMIT_EXCEEDED (OOMKilled / exit code 137) -> Don't retry this request
RUNTIME_ERROR -> Don't retry this request
SYSTEM_ERROR -> Don't retry this request -> save logs and send to admin
RUNNING -> Retry this request -> delete the old ones and create new grader runner


The recovery flow:

RabbitMQ -> sends a message -> ACK -> grading successfully
When and How RabbitMQ knows that the message is ACK or UNACK


1. Worker grabs message (Ready -> Unacked)
2. Worker deletes any leftover K8s Job/ConfigMap with the same ID (Idempotency)
3. Worker creates fresh K8s Job + ConfigMap -> waits -> saves result to DB
4. Worker deletes K8s Job + ConfigMap (Cleanup)
5. Worker returns normally -> Spring sends ACK -> RabbitMQ deletes message
