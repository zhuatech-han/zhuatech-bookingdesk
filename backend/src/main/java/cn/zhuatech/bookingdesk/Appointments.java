// 知华科技（上海如静知华信息科技有限公司） · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
package cn.zhuatech.bookingdesk;

import static cn.zhuatech.bookingdesk.Accounts.*;
import static org.springframework.http.HttpStatus.*;

import jakarta.servlet.http.*;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class Appointments {
  final JdbcTemplate db;
  final Accounts users;
  final SecureRandom random = new SecureRandom();
  final ZoneId zone = ZoneId.of("Asia/Shanghai");

  Appointments(JdbcTemplate db, Accounts users) {
    this.db = db;
    this.users = users;
  }

  LocalDate today() {
    return LocalDate.now(zone);
  }

  LocalDate date(String d) {
    try {
      return LocalDate.parse(Objects.toString(d, ""));
    } catch (DateTimeException ex) {
      throw new ResponseStatusException(BAD_REQUEST, "日期无效");
    }
  }

  void future(LocalDate day) {
    check(!day.isBefore(today()) && !day.isAfter(today().plusDays(29)));
  }

  boolean upcoming(LocalDate d, int t) {
    return d.atStartOfDay().plusMinutes(t).isAfter(LocalDateTime.now(zone));
  }

  void ensure(boolean ok, String msg) {
    if (!ok) throw new ResponseStatusException(CONFLICT, msg);
  }

  void store(String code) {
    check("A".equals(code) || "B".equals(code));
  }

  int lock(String code) {
    store(code);
    // All writes take the same store lock first; READ COMMITTED sees the last committed occupancy.
    return db.queryForObject(
        "select revision from bd_store where code=? for update", Integer.class, code);
  }

  Actor staff(HttpSession s, String permission, String code) {
    store(code);
    var a = users.require(s, permission);
    if (!a.admin() && !code.equals(a.desk()))
      throw new ResponseStatusException(FORBIDDEN, "无权管理其他门店");
    return a;
  }

  Map<String, Object> one(String sql, Object... args) {
    var rows = db.queryForList(sql, args);
    if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "记录不存在或不可用");
    return rows.getFirst();
  }

  int num(Map<String, Object> r, String k) {
    return ((Number) r.get(k)).intValue();
  }

  String identity(String key) {
    if (key == null || !key.matches("[a-f0-9-]{36}"))
      throw new ResponseStatusException(UNAUTHORIZED, "请刷新页面后重试");
    return key;
  }

  @GetMapping("/catalog")
  Map<String, Object> catalog(
      @CookieValue(name = "BD_VISITOR", required = false) String key, HttpServletResponse res) {
    if (key == null || !key.matches("[a-f0-9-]{36}")) {
      var cookie = new Cookie("BD_VISITOR", UUID.randomUUID().toString());
      cookie.setHttpOnly(true);
      cookie.setSecure(users.secureCookie());
      cookie.setPath("/api");
      cookie.setMaxAge(90 * 86400);
      cookie.setAttribute("SameSite", "Strict");
      res.addCookie(cookie);
    }
    return Map.of(
        "today",
        today(),
        "stores",
        db.queryForList("select * from bd_store order by code"),
        "services",
        db.queryForList("select * from bd_service where active=1 order by id"),
        "staff",
        db.queryForList("select * from bd_staff where active=1 order by id"));
  }

  Schedule schedule(int staff, LocalDate day, int capacity) {
    var rows =
        db.query(
            "select start_min,end_min,pause_min,resume_min,capacity from bd_shift where staff=? and workday=?",
            (rs, i) ->
                new Schedule(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5)),
            staff,
            day);
    return rows.isEmpty() ? new Schedule(540, 1080, 720, 780, capacity) : rows.getFirst();
  }

  List<Schedule.Period> busy(int staff, LocalDate day, String except) {
    return db.query(
        "select start_min,end_min from bd_booking where staff=? and workday=? and phase in ('booked','arrived','done') and id<>?",
        (rs, i) -> new Schedule.Period(rs.getInt(1), rs.getInt(2)),
        staff,
        day,
        except);
  }

  Map<String, Object> employee(String store, int id) {
    return one("select * from bd_staff where id=? and store=?", id, store);
  }

  Map<String, Object> service(String store, int id) {
    return one("select * from bd_service where id=? and store=?", id, store);
  }

  Map<String, Object> owned(String key, String id) {
    return one("select * from bd_booking where id=? and owner_key=?", id, identity(key));
  }

  @GetMapping("/slots")
  List<Schedule.Slot> slots(
      @RequestParam String store,
      @RequestParam int staff,
      @RequestParam int service,
      @RequestParam String day,
      @RequestParam(defaultValue = "") String move,
      @CookieValue(name = "BD_VISITOR", required = false) String key) {
    var d = date(day);
    future(d);
    var e = employee(store, staff);
    var item = service(store, service);
    check(num(e, "active") == 1 && num(item, "active") == 1);
    int length = num(item, "minutes");
    if (!move.isEmpty()) {
      var r = owned(key, move);
      check(num(r, "service") == service && "booked".equals(r.get("phase")));
      length = num(r, "end_min") - num(r, "start_min");
    }
    var plan = schedule(staff, d, num(e, "capacity"));
    var used = busy(staff, d, move);
    List<Schedule.Slot> result = new ArrayList<>();
    for (int t = plan.start(); t + length <= plan.end(); t += 15) {
      if (plan.covers(t, t + length) && upcoming(d, t))
        result.add(new Schedule.Slot(t, t + length, plan.left(t, t + length, used)));
    }
    return result;
  }

  static final String COLUMNS =
      "id,store,staff,service,staff_name,service_name,cast(workday as char) as day,start_min,end_min,phase,version,customer,created_ms";

  @GetMapping("/mine")
  List<Map<String, Object>> mine(@CookieValue(name = "BD_VISITOR", required = false) String key) {
    return db.queryForList(
        "select " + COLUMNS + ",pin from bd_booking where owner_key=? order by created_ms desc",
        identity(key));
  }

  record Request(
      String store,
      int staff,
      int service,
      String day,
      int start,
      String customer,
      String phone,
      String id,
      int version,
      String action,
      int minutes) {}

  @PostMapping("/customer/change")
  @Transactional
  Map<String, Object> change(
      @CookieValue(name = "BD_VISITOR", required = false) String key, @RequestBody Request q) {
    identity(key);
    lock(q.store());
    String id = q.id();
    boolean create = "book".equals(q.action());
    Map<String, Object> old = Map.of();
    if (!create) {
      old = owned(key, id);
      check(q.store().equals(old.get("store")));
      ensure(
          "booked".equals(old.get("phase"))
              && num(old, "version") == q.version()
              && upcoming(date(old.get("workday").toString()), num(old, "start_min")),
          "预约已变化或已开始，请重新查询");
      if ("cancel".equals(q.action())) {
        db.update("update bd_booking set phase='cancelled',version=version+1 where id=?", id);
        users.audit("guest", "cancel", id, "成功");
        return Map.of("id", id);
      }
      check("move".equals(q.action()) && q.service() == num(old, "service"));
    } else {
      check(id != null && id.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}"));
      ensure(
          db.queryForObject("select count(*) from bd_booking where id=?", Integer.class, id) == 0,
          "请求已处理，请查我的预约");
    }
    var d = date(q.day());
    future(d);
    int a = q.start();
    check(a >= 0 && a < 1440 && a % 15 == 0);
    var item = service(q.store(), q.service());
    var e = employee(q.store(), q.staff());
    ensure(num(e, "active") == 1 && num(item, "active") == 1, "项目或人员已停用");
    int minutes = create ? num(item, "minutes") : num(old, "end_min") - num(old, "start_min");
    ensure(minutes == q.minutes(), "时长有变化，请刷新");
    int b = a + minutes;
    var plan = schedule(q.staff(), d, num(e, "capacity"));
    ensure(upcoming(d, a) && plan.left(a, b, busy(q.staff(), d, id)) > 0, "该时段已满或不在排班内，请另选时间");
    ensure(
        db.queryForObject(
                "select count(*) from bd_booking where owner_key=? and store=? and workday=? and start_min<? and end_min>? and phase in ('booked','arrived') and id<>?",
                Integer.class,
                key,
                q.store(),
                d,
                b,
                a,
                id)
            == 0,
        "与您在本店的预约冲突");
    if (create) {
      check(q.phone() != null && q.phone().matches("1[3-9][0-9]{9}"));
      db.update(
          "insert into bd_booking values(?,?,?,?,?,?,?,?,?,?, 'booked',1,?,?,?,?)",
          id,
          key,
          q.store(),
          q.staff(),
          q.service(),
          item.get("title"),
          e.get("title"),
          d,
          a,
          b,
          text(q.customer(), 24),
          q.phone(),
          String.valueOf(100000 + random.nextInt(900000)),
          System.currentTimeMillis());
    } else {
      ensure(
          !d.toString().equals(old.get("workday").toString())
              || a != num(old, "start_min")
              || q.staff() != num(old, "staff"),
          "请选择新时段或人员");
      db.update(
          "update bd_booking set staff=?,staff_name=?,workday=?,start_min=?,end_min=?,version=version+1 where id=?",
          q.staff(),
          e.get("title"),
          d,
          a,
          b,
          id);
    }
    String before =
        create
            ? ""
            : old.get("workday") + "/" + old.get("start_min") + "/#" + old.get("staff") + " → ";
    users.audit("guest", q.action(), id + " " + before + d + "/" + a + "/#" + q.staff(), "成功");
    return Map.of("id", id);
  }

  @GetMapping("/calendar")
  Map<String, Object> calendar(
      HttpSession session,
      @RequestParam String store,
      @RequestParam String day,
      @RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "") String phase,
      @RequestParam(defaultValue = "1") int page) {
    staff(session, "desk", store);
    var d = date(day);
    check(keyword.length() <= 64 && page > 0);
    var week =
        db.queryForList(
            "select cast(workday as char) as day,count(*) as qty from bd_booking where store=? and workday between ? and ? group by workday",
            store,
            d,
            d.plusDays(6));
    String where =
        " from bd_booking where store=? and workday=? and (?='' or phase=?) and locate(?,concat_ws(' ',customer,phone,staff_name,service_name,id))>0";
    Object[] args = {store, d, phase, phase, keyword.strip()};
    int total = db.queryForObject("select count(*)" + where, Integer.class, args);
    int p = Math.min(page, Math.max(1, (total + 9) / 10));
    return Map.of(
        "week",
        week,
        "total",
        total,
        "page",
        p,
        "rows",
        db.queryForList(
            "select "
                + COLUMNS
                + ",phone"
                + where
                + " order by start_min,id limit 10 offset "
                + ((p - 1) * 10),
            args));
  }

  record Process(String store, String id, int version, String action, String pin) {}

  @Transactional
  @PostMapping("/process")
  Map<String, Object> process(HttpSession s, @RequestBody Process q) {
    var a = staff(s, "desk", q.store());
    lock(q.store());
    var r = one("select * from bd_booking where store=? and id=?", q.store(), q.id());
    ensure(q.version() == num(r, "version"), "预约已变化，请刷新");
    boolean booked = "booked".equals(r.get("phase"));
    var d = date(r.get("workday").toString());
    String phase =
        switch (text(q.action(), 16)) {
          case "arrive" -> {
            ensure(booked && today().equals(d), "只可核验今日待到店预约");
            ensure(r.get("pin").equals(q.pin()), "核验码不正确");
            yield "arrived";
          }
          case "finish" -> {
            ensure("arrived".equals(r.get("phase")), "请先核验到店");
            yield "done";
          }
          case "miss" -> {
            ensure(booked && !upcoming(d, num(r, "start_min")), "预约尚未开始或状态已变化");
            yield "missed";
          }
          case "cancel" -> {
            ensure(booked, "仅可取消待到店预约");
            yield "cancelled";
          }
          default -> throw new ResponseStatusException(BAD_REQUEST);
        };
    db.update("update bd_booking set phase=?,version=version+1 where id=?", phase, q.id());
    users.audit(a.login(), q.action(), q.id(), "成功");
    return Map.of("phase", phase);
  }

  @GetMapping("/settings")
  Map<String, Object> settings(
      HttpSession session, @RequestParam String store, @RequestParam String day) {
    staff(session, "site", store);
    var d = date(day);
    future(d);
    var people = db.queryForList("select * from bd_staff where store=? order by id", store);
    for (var e : people) e.put("shift", schedule(num(e, "id"), d, num(e, "capacity")));
    return Map.of(
        "store",
        one("select * from bd_store where code=?", store),
        "services",
        db.queryForList("select * from bd_service where store=? order by id", store),
        "staff",
        people);
  }

  record Setting(
      String kind,
      String store,
      int revision,
      int id,
      String title,
      int minutes,
      int capacity,
      int active,
      String day,
      Schedule shift) {}

  @Transactional
  @PostMapping("/settings")
  Map<String, Object> configure(HttpSession s, @RequestBody Setting q) {
    var actor = staff(s, "site", q.store());
    ensure(lock(q.store()) == q.revision(), "配置已更新，请刷新后重试");
    check(q.active() == 0 || q.active() == 1);
    String name = "shift".equals(q.kind()) ? "" : text(q.title(), 32);
    switch (text(q.kind(), 16)) {
      case "store" -> db.update("update bd_store set title=? where code=?", name, q.store());
      case "service" -> {
        check(q.minutes() >= 15 && q.minutes() <= 240 && q.minutes() % 15 == 0);
        if (q.id() == 0)
          db.update(
              "insert into bd_service(store,title,minutes,active) values(?,?,?,?)",
              q.store(),
              name,
              q.minutes(),
              q.active());
        else {
          service(q.store(), q.id());
          db.update(
              "update bd_service set title=?,minutes=?,active=? where id=?",
              name,
              q.minutes(),
              q.active(),
              q.id());
        }
      }
      case "staff" -> {
        check(q.capacity() >= 1 && q.capacity() <= 12);
        if (q.id() == 0)
          db.update(
              "insert into bd_staff(store,title,capacity,active) values(?,?,?,?)",
              q.store(),
              name,
              q.capacity(),
              q.active());
        else {
          var e = employee(q.store(), q.id());
          if (q.capacity() < num(e, "capacity"))
            for (int i = 0; i < 30; i++) {
              var d = today().plusDays(i);
              ensure(schedule(q.id(), d, q.capacity()).keeps(busy(q.id(), d, "")), "默认容量低于已有预约占用");
            }
          db.update(
              "update bd_staff set title=?,capacity=?,active=? where id=?",
              name,
              q.capacity(),
              q.active(),
              q.id());
        }
      }
      case "shift" -> {
        var day = date(q.day());
        future(day);
        employee(q.store(), q.id());
        var p = q.shift();
        check(p != null && p.valid());
        ensure(p.keeps(busy(q.id(), day, "")), "排班与已有预约冲突，请先处理预约");
        db.update("delete from bd_shift where staff=? and workday=?", q.id(), day);
        db.update(
            "insert into bd_shift values(?,?,?,?,?,?,?)",
            q.id(),
            day,
            p.start(),
            p.end(),
            p.pause(),
            p.resume(),
            p.capacity());
      }
      default -> throw new ResponseStatusException(BAD_REQUEST);
    }
    db.update("update bd_store set revision=revision+1 where code=?", q.store());
    users.audit(
        actor.login(),
        "config." + q.kind(),
        q.store()
            + " "
            + q.id()
            + " "
            + ("shift".equals(q.kind()) ? q.day() + " " + q.shift() : name),
        "成功");
    return Map.of("ok", true);
  }
}
