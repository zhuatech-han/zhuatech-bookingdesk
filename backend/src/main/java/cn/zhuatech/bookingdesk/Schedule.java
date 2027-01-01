// 知华科技 · https://www.zhuatech.cn/
package cn.zhuatech.bookingdesk;

import java.util.List;

record Schedule(int start, int end, int pause, int resume, int capacity) {
  record Period(int start, int end) {}

  record Slot(int start, int end, int left) {}

  boolean valid() {
    return start >= 0
        && start < end
        && end < 1440
        && pause >= start
        && pause <= resume
        && resume <= end
        && capacity >= 0
        && capacity <= 12
        && (start % 15 | end % 15 | pause % 15 | resume % 15) == 0;
  }

  boolean covers(int a, int b) {
    return a >= start && b <= end && a < b && (pause == resume || b <= pause || a >= resume);
  }

  // Occupancy is measured per half-open quarter, never by counting the union of overlapping orders.
  int left(int a, int b, List<Period> busy) {
    if (!covers(a, b)) return 0;
    int free = capacity;
    for (int t = a; t < b; t += 15) {
      int used = 0;
      for (var p : busy) if (p.start() <= t && p.end() > t) used++;
      free = Math.min(free, capacity - used);
    }
    return free;
  }

  boolean keeps(List<Period> busy) {
    for (var p : busy)
      if (!covers(p.start(), p.end()) || left(p.start(), p.end(), busy) < 0) return false;
    return true;
  }
}
