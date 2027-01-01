// 知华科技 · https://www.zhuatech.cn/
package cn.zhuatech.bookingdesk;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ScheduleTest {
  Schedule plan = new Schedule(540, 1080, 720, 780, 2);
  List<Schedule.Period> used =
      List.of(new Schedule.Period(540, 600), new Schedule.Period(600, 660));

  @Test
  void halfOpen() {
    assertEquals(2, plan.left(660, 720, used));
  }

  @Test
  void peak() {
    assertEquals(1, plan.left(540, 660, used));
  }

  @Test
  void lunch() {
    assertFalse(plan.covers(690, 795));
  }

  @Test
  void end() {
    assertFalse(plan.covers(1065, 1095));
  }

  @Test
  void pauseBoundary() {
    assertTrue(plan.covers(780, 870));
  }

  @Test
  void dayOff() {
    assertFalse(new Schedule(540, 1080, 720, 780, 0).keeps(used));
  }

  @Test
  void quarters() {
    assertFalse(new Schedule(541, 1080, 720, 780, 1).valid());
  }

  @Test
  void overlap() {
    assertEquals(
        0,
        plan.left(555, 705, List.of(new Schedule.Period(570, 645), new Schedule.Period(630, 690))));
  }

  @Test
  void legacy() {
    assertTrue(plan.keeps(used));
  }
}
