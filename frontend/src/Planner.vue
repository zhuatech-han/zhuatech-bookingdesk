<!-- 知华科技 · https://www.zhuatech.cn/ -->
<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from "vue";
import { names, time, range, add, weekday } from "./common.js";
import RecordDrawer from "./RecordDrawer.vue";
import StatusText from "./StatusText.vue";
import Settings from "./Settings.vue";
const props = defineProps({
  kind: { type: String, required: true },
  me: { type: Object, required: true },
  api: { type: Function, required: true },
});
const catalog = ref(),
  store = ref(props.me.desk),
  day = ref(""),
  data = ref(),
  wait = ref(true),
  error = ref(""),
  notice = ref(""),
  detail = ref(),
  edit = ref(),
  action = ref(""),
  pin = ref(""),
  saving = ref(false),
  fail = ref(""),
  keyword = ref(""),
  phase = ref("");
const labels = {
  arrive: "到店核验",
  miss: "登记爽约",
  finish: "完成服务",
  cancel: "取消预约",
};
const details = computed(() => {
  const r = detail.value;
  return r
    ? {
        门店: catalog.value.stores.find((x) => x.code === store.value)?.title,
        服务: r.service_name,
        预约日期: r.day,
        "时段（北京时间）": range(r),
        服务人员: r.staff_name,
        联系电话: r.phone,
        提交时间: new Date(r.created_ms).toLocaleString("zh-CN", {
          timeZone: "Asia/Shanghai",
        }),
      }
    : {};
});
const actions = computed(() => {
  const r = detail.value;
  if (r?.phase === "arrived") return ["finish"];
  if (r?.phase !== "booked") return [];
  const a = [];
  if (day.value === catalog.value.today) a.push("arrive");
  if (Date.now() >= Date.parse(r.day + "T" + time(r.start_min) + ":00+08:00"))
    a.push("miss");
  return [...a, "cancel"];
});
let seq = 0,
  applied = { keyword: "", phase: "" },
  current = 1;
async function load(page = current) {
  const token = ++seq;
  current = page;
  wait.value = true;
  error.value = "";
  try {
    const c = await props.api("catalog");
    if (token !== seq) return;
    catalog.value = c;
    if (!day.value) day.value = c.today;
    const q = new URLSearchParams({
      store: store.value,
      day: day.value,
      ...applied,
      page,
    });
    const result = await props.api(
      (props.kind === "desk" ? "calendar?" : "settings?") + q,
    );
    if (token === seq) {
      data.value = result;
      current = result.page || 1;
    }
  } catch (e) {
    if (token === seq) error.value = e.message;
  } finally {
    if (token === seq) wait.value = false;
  }
}
function search(reset = false) {
  if (reset) {
    keyword.value = "";
    phase.value = "";
  }
  applied = { keyword: keyword.value, phase: phase.value };
  notice.value = "";
  load(1);
}
function select(d) {
  if (!d) return;
  if (
    props.kind === "site" &&
    (d < catalog.value.today || d > add(catalog.value.today, 29))
  ) {
    error.value = "排班日期须在未来 30 天内";
    return;
  }
  day.value = d;
  notice.value = "";
  load(1);
}
function promptAction(k) {
  action.value = k;
  pin.value = "";
  fail.value = "";
  edit.value.showModal();
}
async function submit() {
  if (saving.value) return;
  saving.value = true;
  fail.value = "";
  try {
    const { id, version } = detail.value;
    await props.api("process", {
      store: store.value,
      id,
      version,
      action: action.value,
      pin: pin.value,
    });
    edit.value.close();
    detail.value = null;
    notice.value = labels[action.value] + "成功";
    await load();
  } catch (e) {
    fail.value = e.message;
  } finally {
    saving.value = false;
  }
}
onMounted(() => load());
onBeforeUnmount(() => seq++);
defineExpose({ refresh: () => load() });
</script>
<template>
  <div v-if="catalog" class="bar period">
    <select
      v-model="store"
      aria-label="门店"
      :disabled="!me.admin"
      @change="select(day)"
    >
      <option v-for="o in catalog.stores" :key="o.code" :value="o.code">
        {{ o.code }} · {{ o.title }}
      </option>
    </select>
    <input
      type="date"
      aria-label="日期"
      :value="day"
      :min="kind === 'site' ? catalog.today : undefined"
      :max="kind === 'site' ? add(catalog.today, 29) : undefined"
      @change="select($event.target.value)"
    />
    <button @click="select(catalog.today)">今天</button
    ><span class="muted">北京时间</span>
  </div>
  <p v-if="error" role="alert">
    {{ error }} <button @click="load()">重试</button>
  </p>
  <p v-else-if="wait" role="status">正在加载…</p>
  <template v-else-if="data">
    <p v-if="notice && kind === 'site'" role="status">{{ notice }}</p>
    <Settings
      v-if="kind === 'site'"
      :data="data"
      :api="api"
      :day="day"
      @saved="
        notice = '已保存';
        load();
      "
    />
    <template v-else>
      <div class="week">
        <button
          v-for="d in Array.from({ length: 7 }, (_, i) => add(day, i))"
          :key="d"
          :aria-pressed="day === d"
          @click="select(d)"
        >
          <span>{{ weekday(d) }}</span
          ><strong>{{ d.slice(5).replace("-", "/") }}</strong
          ><small>{{ data.week.find((x) => x.day === d)?.qty || 0 }} 单</small>
        </button>
      </div>
      <form class="filters" @submit.prevent="search()">
        <input
          v-model="keyword"
          aria-label="关键词"
          placeholder="顾客、手机号、人员、服务或单号"
          maxlength="64"
          type="search"
        /><select v-model="phase" aria-label="状态">
          <option value="">全部状态</option>
          <option v-for="(n, k) in names" :key="k" :value="k">
            {{ n }}
          </option></select
        ><button class="primary">查询</button
        ><button type="button" @click="search(true)">重置</button>
      </form>
      <p v-if="notice" role="status">{{ notice }}</p>
      <div class="desktop-record-table">
        <table>
          <thead>
            <tr>
              <th>顾客 / 预约号</th>
              <th>预约时段</th>
              <th>服务项目</th>
              <th>服务人员</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in data.rows" :key="r.id">
              <td>
                <button class="link name" @click="detail = r">
                  {{ r.customer }}</button
                ><small class="code-line">{{ r.id.slice(0, 8) }}</small>
              </td>
              <td>{{ range(r) }}</td>
              <td>{{ r.service_name }}</td>
              <td>{{ r.staff_name }}</td>
              <td><StatusText :text="names[r.phase]" /></td>
              <td>
                <button class="link inspect" @click="detail = r">
                  查看详情
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="mobile-record-list">
        <article v-for="r in data.rows" :key="r.id">
          <div class="mobile-record-heading">
            <button class="link name" @click="detail = r">
              {{ r.customer }}</button
            ><StatusText :text="names[r.phase]" />
          </div>
          <p>{{ range(r) }}　{{ r.service_name }} · {{ r.staff_name }}</p>
          <div class="row-actions">
            <small>{{ r.id.slice(0, 8) }}</small
            ><span class="spacer"></span
            ><button class="link inspect" @click="detail = r">查看详情</button>
          </div>
        </article>
      </div>
      <div v-if="data.total" class="pager">
        共 {{ data.total }} 条<button
          :disabled="data.page <= 1"
          @click="load(data.page - 1)"
        >
          上一页</button
        >{{ data.page }} / {{ Math.ceil(data.total / 10)
        }}<button
          :disabled="data.page * 10 >= data.total"
          @click="load(data.page + 1)"
        >
          下一页
        </button>
      </div>
      <p v-else class="empty">
        {{ applied.keyword || applied.phase ? "无匹配记录" : "当天暂无预约" }}
      </p>
      <RecordDrawer
        v-if="detail"
        :title="detail.customer"
        @close="detail = null"
        ><div class="detail-context">
          预约详情<StatusText :text="names[detail.phase]" />
        </div>
        <div class="detail-meta">{{ detail.id }}</div>
        <div class="action-bar">
          <button
            v-for="(k, i) in actions"
            :key="k"
            :class="{ primary: i === 0 && k !== 'cancel' }"
            @click="promptAction(k)"
          >
            {{ labels[k] }}
          </button>
        </div>
        <div class="details-grid">
          <template v-for="(v, k) in details" :key="k"
            ><div class="muted">{{ k }}</div>
            <div>{{ v }}</div></template
          >
        </div></RecordDrawer
      >
      <dialog
        ref="edit"
        class="editor"
        @cancel="saving && $event.preventDefault()"
      >
        <form @submit.prevent="submit">
          <h2>{{ labels[action] }}</h2>
          <div class="editor-body">
            <p>
              {{ detail?.customer }} · {{ detail?.service_name }}　{{ day }}
              {{ detail && range(detail) }}
            </p>
            <label v-if="action === 'arrive'"
              ><span>到店核验码</span
              ><input
                v-model="pin"
                inputmode="numeric"
                maxlength="6"
                pattern="[0-9]{6}"
                required
            /></label>
            <p v-else>
              {{
                action === "cancel"
                  ? "取消后将释放该时段。"
                  : "确认后将结束这笔预约。"
              }}
            </p>
            <p v-if="fail" role="alert">{{ fail }}</p>
          </div>
          <div class="bar">
            <button type="button" :disabled="saving" @click="edit.close()">
              返回</button
            ><button class="primary" :disabled="saving">
              确认{{ labels[action] }}
            </button>
          </div>
        </form>
      </dialog>
    </template></template
  >
</template>
