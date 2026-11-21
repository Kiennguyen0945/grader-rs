##

What do I want to do?

A simple websocket that update the grading state in real-time

How can I do this?

The grader-worker will send the message into RabbitMQ -> RabbitMQ updates the websocket and my backend will subcribem my grader-worker to receive the newest state

What should I do now?


Configure grader-worker state producer
	Publish the running status
	Publish the successful status
	Publish the failure status

Configure grader-backend state consumer
	Send the message into websocket


 1. grader-worker: Publish { submissionId, gradingRunId, status, grade } to submission.
  status.queue on RUNNING, success, and failure (after DB save).
  2. grader-backend:
      • Add spring-boot-starter-websocket to pom.xml.
      • Permit /ws/** in src/main/java/com/example/demo/security/SecurityConfig.java.
      • Create websocket/WebSocketConfig.java (@EnableWebSocketMessageBroker, /ws endpoint,
      /topic simple broker, JWT ChannelInterceptor on CONNECT).
      • Create rabbitmq/SubmissionStatusConsumer.java (@RabbitListener ->
      SimpMessagingTemplate.convertAndSend("/topic/submissions/" + id, event)).
  3. frontend/: Add @stomp/stompjs, proxy /ws in frontend/vite.config.ts, and subscribe in
  frontend/src/views/WorkspaceView.tsx.

