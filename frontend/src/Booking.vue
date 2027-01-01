<!-- 知华科技 · https://www.zhuatech.cn/ -->
<script setup>
import { ref, computed, onMounted, nextTick } from "vue";
import { add, weekday, request, time, range, names } from "./common.js";
import StatusText from "./StatusText.vue";
const catalog = ref(),
  store = ref("A"),
  staff = ref(),
  service = ref(),
  day = ref(""),
  slots = ref([]),
  chosen = ref(),
  mine = ref([]),
  view = ref("book"),
  moving = ref(),
  customer = ref(""),
  phone = ref(""),
  pending = ref(false),
  loading = ref(false),
  error = ref(""),
  notice = ref(""),
  cancel = ref(),
  target = ref(),
  code = ref("");
const people = computed(() =>
  catalog.value.staff.filter((x) => x.store === store.value),
);
const items = computed(() =>
  catalog.value.services.filter((x) => x.store === store.value),
);
const minutes = computed(() =>
  moving.value
    ? moving.value.end_min - moving.value.start_min
    : items.value.find((x) => x.id === service.value)?.minutes,
);
const title = (k) => catalog.value.stores.find((x) => x.code === k)?.title;
let seq = 0,
  requestId;
async function refresh() {
  const token = ++seq;
  error.value = "";
  chosen.value = null;
  slots.value = [];
  loading.value = true;
  try {
    if (!catalog.value) {
      const c = await request("catalog");
      if (token !== seq) return;
      catalog.value = c;
      day.value = c.today;
    }
    if (view.value === "mine") {
      const rows = await request("mine");
      if (token === seq) mine.value = rows;
      return;
    }
    if (!people.value.some((x) => x.id === staff.value))
      staff.value = people.value[0]?.id;
    if (!moving.value && !items.value.some((x) => x.id === service.value))
      service.value = items.value[0]?.id;
    if (!staff.value || !service.value) return;
    const q = new URLSearchParams({
      staff: staff.value,
      service: service.value,
      day: day.value,
      store: store.value,
      move: moving.value?.id || "",
    });
    const list = await request("slots?" + q);
    if (token === seq) slots.value = list;
  } catch (e) {
    if (token === seq) error.value = e.message;
  } finally {
    if (token === seq) loading.value = false;
  }
}
function open(page, r) {
  if (pending.value) return;
  notice.value = "";
  moving.value = r;
  window.scrollTo(0, 0);
  view.value = page;
  if (r) {
    store.value = r.store;
    staff.value = r.staff;
    service.value = r.service;
    day.value = r.day;
  }
  refresh();
}
function pick(d) {
  if (d < catalog.value.today || d > add(catalog.value.today, 29)) {
    error.value = "请选择未来 30 天内的日期";
    return;
  }
  day.value = d;
  refresh();
}
function choose(t) {
  chosen.value = t;
  requestId = crypto.randomUUID();
  nextTick(() =>
    document.querySelector(".order")?.scrollIntoView({ block: "nearest" }),
  );
  error.value = "";
}
const canChange = (r) =>
  r.phase === "booked" &&
  Date.parse(r.day + "T" + time(r.start_min) + ":00+08:00") > Date.now();
async function send(action, r) {
  if (pending.value) return;
  pending.value = true;
  error.value = "";
  try {
    const result = await request("customer/change", {
      action,
      id: r?.id || requestId,
      version: r?.version || 0,
      store: r?.store || store.value,
      service: service.value,
      staff: staff.value,
      day: day.value,
      start: chosen.value?.start ?? 0,
      customer: customer.value,
      phone: phone.value,
      minutes: minutes.value,
    });
    cancel.value.close();
    target.value = null;
    moving.value = null;
    view.value = "mine";
    window.scrollTo(0, 0);
    code.value = result.id;
    notice.value = { book: "预约成功", move: "已改期", cancel: "已取消预约" }[
      action
    ];
    await refresh();
  } catch (e) {
    error.value = e.message;
  } finally {
    pending.value = false;
  }
}
onMounted(refresh);
</script>
<template>
  <header class="topbar">
    <a class="brand" href="/">知华科技<span>综合预约</span></a
    ><span class="spacer"></span><a href="/admin.html">商户登录</a>
  </header>
  <main class="guest">
    <nav class="tabs">
      <button
        :aria-pressed="view === 'book'"
        :disabled="pending"
        @click="open('book')"
      >
        {{ moving ? "预约改期" : "到店预约" }}</button
      ><button
        :disabled="pending"
        :aria-pressed="view === 'mine'"
        @click="open('mine')"
      >
        我的预约
      </button>
    </nav>
    <p v-if="notice" role="status">{{ notice }}</p>
    <template v-if="catalog">
      <form
        v-if="view === 'book'"
        @submit.prevent="send(moving ? 'move' : 'book', moving)"
      >
        <fieldset :disabled="pending" class="picker">
          <div class="choices">
            <label
              >门店<select
                v-model="store"
                :disabled="!!moving"
                @change="refresh"
              >
                <option
                  v-for="x in catalog.stores"
                  :key="x.code"
                  :value="x.code"
                >
                  {{ x.title }}
                </option>
              </select></label
            >
            <label
              >服务人员<select v-model="staff" @change="refresh">
                <option v-for="x in people" :key="x.id" :value="x.id">
                  {{ x.title }}
                </option>
              </select></label
            >
            <label
              >服务项目<select
                v-model="service"
                :disabled="!!moving"
                @change="refresh"
              >
                <option v-for="x in items" :key="x.id" :value="x.id">
                  {{ x.title }} · {{ moving ? minutes : x.minutes }} 分钟
                </option>
              </select></label
            >
          </div>
          <p v-if="moving" class="original">
            原约　{{ moving.day }}　{{ range(moving) }} ·
            {{ moving.staff_name }}　<button
              class="link"
              type="button"
              @click="open('mine')"
            >
              返回
            </button>
          </p>
          <div class="date-head">
            <h2>预约日期</h2>
            <input
              aria-label="预约日期"
              type="date"
              :value="day"
              :min="catalog.today"
              :max="add(catalog.today, 29)"
              @change="$event.target.value && pick($event.target.value)"
            />
          </div>
          <div class="week">
            <button
              v-for="d in Array.from({ length: 7 }, (_, i) =>
                add(
                  catalog.today,
                  i +
                    Math.min(
                      23,
                      Math.max(
                        0,
                        Math.floor(
                          (Date.parse(day) -
                            Date.parse(catalog.today) -
                            3 * 86400000) /
                            86400000,
                        ),
                      ),
                    ),
                ),
              )"
              :key="d"
              type="button"
              :aria-pressed="d === day"
              @click="pick(d)"
            >
              <span>{{ d === catalog.today ? "今天" : weekday(d) }}</span
              ><strong>{{ d.slice(5).replace("-", "/") }}</strong>
            </button>
          </div>
          <div class="date-head">
            <h2>可约时段</h2>
            <small>北京时间 · {{ minutes || 0 }} 分钟</small>
          </div>
          <p v-if="loading" role="status">正在加载…</p>
          <p v-else-if="!slots.some((t) => t.left) && !error" class="empty">
            当天暂无空档，请换个日期或人员
          </p>
          <div class="slots">
            <button
              v-for="t in slots"
              :key="t.start"
              :disabled="!t.left"
              type="button"
              :aria-pressed="t === chosen"
              @click="choose(t)"
            >
              {{ time(t.start)
              }}<small>{{ t.left ? "余 " + t.left : "约满" }}</small>
            </button>
          </div>
          <div v-if="chosen" class="order">
            <h2>
              {{ day }}　{{ time(chosen.start) }} – {{ time(chosen.end) }}
            </h2>
            <div v-if="!moving" class="contact">
              <label
                >姓名<input
                  v-model.trim="customer"
                  required
                  maxlength="24"
                  autocomplete="name" /></label
              ><label
                >手机号码<input
                  v-model.trim="phone"
                  required
                  type="tel"
                  pattern="1[3-9][0-9]{9}"
                  maxlength="11"
                  autocomplete="tel"
              /></label>
            </div>
            <button class="primary">
              {{ moving ? "确认改期" : "确认预约" }}
            </button>
          </div>
        </fieldset>
      </form>
      <template v-else>
        <p v-if="loading" role="status">正在加载…</p>
        <p v-else-if="!mine.length && !error" class="empty">
          当前浏览器暂无预约
        </p>
        <article
          v-for="r in [...mine].sort(
            (a, b) => Number(b.id === code) - Number(a.id === code),
          )"
          :key="r.id"
          class="receipt"
        >
          <div class="mobile-record-heading">
            <h2>{{ r.service_name }}</h2>
            <StatusText :text="names[r.phase]" />
          </div>
          <strong>{{ r.day }}　{{ range(r) }}</strong>
          <p>{{ title(r.store) }} · {{ r.staff_name }}</p>
          <div v-if="r.phase === 'booked'" class="voucher">
            到店核验码 <b>{{ r.pin }}</b>
          </div>
          <small>预约号　{{ r.id.slice(0, 8) }}</small>
          <div v-if="canChange(r)" class="row-actions">
            <button :disabled="pending" @click="open('book', r)">改期</button
            ><button
              class="link"
              :disabled="pending"
              @click="
                target = r;
                error = '';
                cancel.showModal();
              "
            >
              取消预约
            </button>
          </div>
        </article></template
      >
    </template>
    <p v-if="error && !target" role="alert">
      {{ error }}　<button class="link" @click="refresh">刷新</button>
    </p>
    <footer class="app-footer">
      上海如静知华信息科技有限公司　<a href="https://www.zhuatech.cn/"
        >知华科技</a
      >
    </footer>
  </main>
  <dialog
    ref="cancel"
    class="editor"
    @cancel="pending && $event.preventDefault()"
    @close="
      target = null;
      error = '';
    "
  >
    <h2>取消预约</h2>
    <div v-if="target" class="editor-body">
      {{ target.day }}　{{ range(target) }} · {{ target.service_name }}
      <p>取消后将释放时段。</p>
      <p v-if="error" role="alert">{{ error }}</p>
    </div>
    <div class="bar">
      <button :disabled="pending" @click="cancel.close()">保留预约</button
      ><button
        class="primary"
        :disabled="pending"
        @click="send('cancel', target)"
      >
        确认取消
      </button>
    </div>
  </dialog>
</template>
