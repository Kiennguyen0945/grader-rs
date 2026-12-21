The problem right now is that my grading system is strict

For example:

Input:
"2 \r\n3"

Expected Output:
"2\n3"

The result: Wrong Answer

Which is totally wrong


So I write a normalized_lines function:

It is simple

Gets the string
Replaces the window spacing "\r\n" or linux spacing "\n" with \n
Converts into a list of String
Creates start and end cursor
Moves the cursor across the list
Cuts the trailing spaces at the start and the end of the list using subString



Trace with ["", "", "2", "", "3", "", ""]
index:    0    1    2    3    4    5    6
value:   ""   ""   "2"   ""   "3"   ""   ""
          ▲start                        ▲end
Loop 1 — advance start past leading empties:
get(0) = ""  → empty → start = 1
get(1) = ""  → empty → start = 2
get(2) = "2" → not empty → stop
Loop 2 — retreat end past trailing empties:
get(6) = ""  → empty → end = 5
get(5) = ""  → empty → end = 4
get(4) = "3" → not empty → stop


Token Float

Is "4.9999" equal to "5.0"? 

This function coverts a string into tokens to be proceeded correctly:   boolean compareTokensFloat(String a, String e, double absEps, double relEps)

Why do we turn a string into tokens?

We can't format multiple numbers at once
Formatting different numbers and compare them to each other

What is absEps and relEps?



1. absEps — absolute tolerance

Pass if the numbers are close in raw distance:


|actual - expected| ≤ absEps

Example with absEps = 1e-6:
Same absEps allows the same absolute wiggle no matter the magnitude.

2. relEps — relative tolerance

Pass if the numbers are close relative to the size of the expected value:


|actual - expected| ≤ relEps × |expected|

i.e. the error is at most relEps as a fraction of expected.

Example with relEps = 1e-6 (i.e. 0.0001%):


Checks nulls
Removes trailing spaces (trim())
Creates a new tokens(array) for actual and expected
  if the String is null or creates new tokens (array) split by `\\s+`
Checks if the




- \s = any whitespace character: [ \t\n\x0B\f\r]
- + = one or more of the preceding

So "\\s+" means "one or more whitespace characters".

"1.0  2.0\t3.0\n4.0".split("\\s+")
// => ["1.0", "2.0", "3.0", "4.0"]

