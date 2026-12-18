Handle Error Stream

There are two error streams
  compileProcess 
  runProcess

Can runProcess returns compileError when running test cases? How can I return the response in this case?

First case:
CompileError: Add an error String in SubmissionResponse and GradingRunResponse
RunProcessError: Add an error String in SubmissionTestResponse

Should I add an error string on submissionResponse? 

Yes. I think it will be easier to query
