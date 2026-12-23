/**
 * E24 Auto study scheduler. {@code engine} is pure and unit-tested: the priority score, the greedy scheduler with
 * hard and soft constraints, and the deadline risk check. {@code service} feeds it from assessments, the calendar
 * and the planner settings, stores the proposed plan, turns accepted blocks into study sessions and re-plans when
 * deadlines or the calendar change.
 */
package com.dayora.study.planner;
