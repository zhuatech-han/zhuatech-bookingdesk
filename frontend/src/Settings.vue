<!-- 知华科技 · https://www.zhuatech.cn/ -->
<script setup>
import { ref } from "vue";
import { time } from "./common.js";
const props = defineProps({
  data: { type: Object, required: true },
  day: { type: String, required: true },
  api: { type: Function, required: true },
});
const emit = defineEmits(["saved"]);
const editor = ref(),
  draft = ref({}),
  saving = ref(false),
  error = ref("");
const title = {
  store: "门店",
  service: "服务项目",
  staff: "服务人员",
  shift: "当日排班",
};
const fields = {
  start: "上班",
  pause: "休息开始",
  resume: "休息结束",
  end: "下班",
};
function edit(kind, r = {}) {
  const { id, title, minutes, capacity, active, shift } = r;
  draft.value = {
    kind,
    id: id || 0,
    title,
    minutes: minutes || 30,
    capacity: capacity || 1,
    active: active ?? 1,
    shift: shift ? { ...shift } : undefined,
    store: props.data.store.code,
    revision: props.data.store.revision,
    day: props.day,
  };
  error.value = "";
  editor.value.showModal();
}
function changeTime(k, value) {
  const [h, m] = value.split(":");
  draft.value.shift[k] = 60 * Number(h) + Number(m);
}
async function save() {
  if (saving.value) return;
  saving.value = true;
  error.value = "";
  try {
    const p = draft.value;
    if (p.kind === "shift") {
      const { start, pause, resume, end } = p.shift;
      if (!(start <= pause && pause <= resume && resume <= end && start < end))
        throw Error("休息必须在上、下班之间");
    }
    await props.api("settings", p);
    editor.value.close();
    emit("saved");
  } catch (e) {
    error.value = e.message;
  } finally {
    saving.value = false;
  }
}
</script>
<template>
  <div class="settings">
    <div class="heading">
      <h2>{{ data.store.title }}</h2>
      <button class="link" @click="edit('store', data.store)">修改店名</button>
    </div>
    <div class="heading">
      <h2>人员排班 · {{ day }}</h2>
      <button class="primary" @click="edit('staff')">新增人员</button>
    </div>
    <div v-for="r in data.staff" :key="r.id" class="setting-row">
      <div>
        <strong>{{ r.title }}</strong
        ><small class="code-line"
          >{{ r.active ? "启用" : "停用" }} · 默认容量 {{ r.capacity }}</small
        >
      </div>
      <div v-if="r.shift.capacity">
        {{ time(r.shift.start) }} – {{ time(r.shift.end) }}　容量
        {{ r.shift.capacity
        }}<small class="code-line">{{
          r.shift.pause === r.shift.resume
            ? "无休息"
            : "休息 " + time(r.shift.pause) + " – " + time(r.shift.resume)
        }}</small>
      </div>
      <div v-else>全天休息</div>
      <div class="row-actions">
        <button class="link" @click="edit('shift', r)">排班</button
        ><button class="link" @click="edit('staff', r)">编辑人员</button>
      </div>
    </div>
    <div class="heading">
      <h2>服务项目</h2>
      <button @click="edit('service')">新增服务</button>
    </div>
    <div v-for="r in data.services" :key="r.id" class="setting-row">
      <div>
        {{ r.title
        }}<small class="code-line">{{ r.active ? "启用" : "停用" }}</small>
      </div>
      <div>{{ r.minutes }} 分钟</div>
      <div class="row-actions">
        <button class="link" @click="edit('service', r)">编辑服务</button>
      </div>
    </div>
  </div>
  <dialog
    ref="editor"
    class="editor"
    @cancel="saving && $event.preventDefault()"
  >
    <form @submit.prevent="save">
      <h2>
        {{ title[draft.kind] }}
        {{ draft.kind === "shift" ? draft.title + " · " + day : "" }}
      </h2>
      <div class="editor-body">
        <template v-if="draft.kind === 'shift'"
          ><label v-for="(label, k) in fields" :key="k"
            ><span>{{ label }}</span
            ><input
              type="time"
              step="900"
              required
              :value="time(draft.shift[k])"
              @change="changeTime(k, $event.target.value)"
          /></label>
          <label
            ><span>容量（0 全天休息）</span
            ><input
              v-model.number="draft.shift.capacity"
              type="number"
              required
              min="0"
              max="12" /></label
        ></template>
        <template v-else
          ><label
            ><span>名称</span
            ><input v-model.trim="draft.title" required maxlength="32"
          /></label>
          <label v-if="draft.kind === 'service'"
            ><span>时长（分钟）</span
            ><input
              v-model.number="draft.minutes"
              type="number"
              required
              step="15"
              min="15"
              max="240"
          /></label>
          <label v-if="draft.kind === 'staff'"
            ><span>默认同时接待数</span
            ><input
              v-model.number="draft.capacity"
              type="number"
              required
              min="1"
              max="12"
          /></label>
          <label v-if="draft.kind !== 'store'"
            ><input
              v-model="draft.active"
              type="checkbox"
              :true-value="1"
              :false-value="0"
            />启用</label
          ></template
        >
        <p v-if="error" role="alert">{{ error }}</p>
      </div>
      <div class="bar">
        <button type="button" :disabled="saving" @click="editor.close()">
          取消</button
        ><button class="primary" :disabled="saving">保存</button>
      </div>
    </form>
  </dialog>
</template>
