# LeetCode harness

Turns a LeetCode question into a Java stub with runnable test cases. Needs a JDK (17+), nothing else.

```
./lc new https://leetcode.com/problems/two-sum/     # or: ./lc new two-sum
# solve src/main/java/problems/p0001_two_sum/Solution.java
./lc test                                           # last one edited, or: ./lc test two-sum / ./lc test 1
./lc list
```

On Windows use `lc.bat` with the same arguments.

**No network, a Premium question, or fetching fails?** Copy the statement and LeetCode's Java stub into a text file
and run `./lc new question.txt` (`-` reads stdin). See `examples/pasted-question.txt`.

Fetching uses LeetCode's unofficial API, so it may break if they change it.

## What you get per problem

| File | Purpose |
|---|---|
| `Solution.java` | Write your answer here; everything below the marker pastes back into LeetCode |
| `cases.txt` | Inputs and expected outputs |
| `problem.txt` | The statement |
| `Run.java` | Run or debug from an IDE (import the repo as a Maven project) |

## cases.txt

Blocks are separated by blank lines. You can paste failing inputs from LeetCode directly; names are optional.

```
# compare: unordered
nums = [2,7,11,15]
target = 9
=> [0,1]

[3,3]
6
```

- No `=>` line: the result is printed without a verdict. Several `=>` lines: any of them is accepted.
- `# compare:` is `exact`, `unordered` (outer list in any order) or `unordered-deep` (every level).
- `# timeout:` is in milliseconds per case (default 5000).
- `# method:` / `# class:` say what to call.
- Doubles match within 1e-5.

Special shapes:

| Problem kind | How to write it |
|---|---|
| Void, in place | `=>` is the first argument afterwards |
| In place with a return value | `=> 2, nums = [1,2,_]` (`_` matches anything) |
| Linked list with a cycle | `head = [3,2,0,-4]`, then `pos = 1` |
| Tree node arguments (LCA) | `p = 5` finds that node in the tree |
| Design (LRUCache etc.) | operations list, arguments list, then `=>` results list |

Not supported: `Node` types (graphs, random pointers), LeetCode-provided APIs such as `isBadVersion`, intersecting
lists, encode/decode pairs, and concurrency problems.

## Harness tests

`mvn test`

Statements imported into `problem.txt` belong to LeetCode; keep that in mind before making your copy public.
