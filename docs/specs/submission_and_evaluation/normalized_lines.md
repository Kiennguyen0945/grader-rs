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

This function coverts a string into tokens to be proceeded correctly


- \s = any whitespace character: [ \t\n\x0B\f\r]
- + = one or more of the preceding

So "\\s+" means "one or more whitespace characters".

"1.0  2.0\t3.0\n4.0".split("\\s+")
// => ["1.0", "2.0", "3.0", "4.0"]

