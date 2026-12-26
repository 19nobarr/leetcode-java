package problems.p0001_two_sum;

import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import lc.structures.*;

// 1. Two Sum
// Everything below this line can be pasted into LeetCode.

class Solution {
    public int[] twoSum(int[] nums, int target) {
        for (int i=0; i < nums.length-1; i++) {
            var iNum = nums[i];
            for (int j=i+1; j < nums.length; j++) {
                var jNum = nums[j];
                if (jNum + iNum == target) {
                    int[] ans = {i, j};
                    return ans;
                }
            }
        }
        return null;
    }
}
