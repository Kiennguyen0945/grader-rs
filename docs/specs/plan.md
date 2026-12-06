# Report preoject plan


## Demo script

What do I actually want to demo?
K8S, RabbitMQ, Websocket -> the heart of my research topics. Bussiness logics 


Pre demo:
Some clear architecture diagrams demonstrating how the sytem works, the data flow. Explaining about the tech stack, why did I choose RabbitMQ and K8S in the first place
A folder structure diagram showing important folders and files. Why did I organize the project like this?

Demo sence:
Authorization and Authentication under the hood
- Automatically get access token based on refresh token


Demo sence:
Student Responsibitly:
- View courses
- View previous submissions
- View assignments
- View assignment description
- Submit submission
- Receive real-time results

Things needed to demonstrate:
Students cannot see hidden test cases input and output
Websocket and real time results

Demo sence:
All submission involving accepting and failure cases:
- COMPILE_ERROR
- ACCEPTED
- WRONG_ANSWER
- TIME_LIMIT_EXCEED
- MEMORY_LIMIT_EXCEED
- RUNTIME_ERROR
- OUTPUT_LIMIT_EXCEED

Things needed to demonstrate:
Handle all cases that a grading system needs to have

Demo sence:
RabbitMQ Queue and K8S Job and Pob -> The heart of the system
- Submit 10 submissions simultaneously
- Open terminal and show the Rabbit MQ involving 8 spring boot threads. k8s kind cluster with pods and jobs are created and running


Things needed to demonstrate:
- How the system behaves under heavy workload

Demo sence:
Kill a pods when it is grading:
- RabbitMQ resends the request
- K8S clears old pods and create a new one
- Return the results

Things needed to demonstrate:
- What will happen if a pod is killed
- Does all the failed submission need a rerun?
- Is system_error recorded?


Demo sence:
Run malicious code:
- Accessing the internet
- Accessing the file sytem

Things needed to demonstrate:
- Showing that the system is relatively safe under malicous code. Althought, I will need to be honest about "absolute infrastructure security" because it still needs more testing


Demo sence:
Lecturer Responsibility: CRUD
- Create a new course
- Enroll a new student
- Create a new assignment
- Create new test cases
- Publish an assignment
- Student can view the assignment


Demo sence:
Lecturer Export Course Result in CSV
Lecture can view leaderboard within each course



The 20/80 tasks:
- Polishing Kubernetes and RabbitMQ with basic error handler
- What is the different between a single container structure (only grader-worker) and kubernetes orchestration (grader worker + multiple grader-runner)
- Adding python programming language into the current system.
- WebSocket configuration -> show real-time results 
- A endpoint which shows all submissions in queue

I have 2 day left


Important tasks but can be finished quickly:
- Export Course Result
- Leaderboard


Bonus points section:
- An admin dashboard with system health 
- Admin can add more runner
- Admin can see pods and jobs in an eye-catching, visualize screens instead of terminal



Tại sao lại chọn K8S?

K8S có nhiệm vụ quan trọng trong việc giới hạn tài nguyên. Tạo thêm một tầng giới hạn nữa ở cấp độ hệ thống (infra)
Nhưng mà việc giới hạn tài nguyên chỉ là một phần

Điểm quan trọng nhất là k8s giúp thực thi untrused code một cách tương đối an toàn, thông qua việc cách ly untrusted code thực thi trong các môi trường độc lập
chặn truy cập internet


Không có k8s thì hệ thống sẽ bị ảnh hưởng thế nào?

đối với grader-worker thì 


Tại sao lại chọn RabbitMQ?

RabbitMQ là một hệ thống quản lý hàng đợi, k8s chỉ có nhiệm vụ là quản lý và cấp phát tài nguyên cho các grader runner.
Nó bị hạn chế trong việc là chạy bao nhiêu, xử lý request thế nào, xử lý lỗi như thế nào

