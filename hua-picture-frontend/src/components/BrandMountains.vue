<template>
  <svg
    class="brand-mountains"
    :class="{ 'is-orchestrated': orchestrated }"
    viewBox="0 0 1200 360"
    preserveAspectRatio="xMidYMax slice"
    aria-hidden="true"
  >
    <!-- 印章红日:落印般由淡转实,再轻轻定住 -->
    <circle class="mountain-sun" cx="920" cy="84" r="28" fill="#a63b2f" opacity="0.85" />
    <!-- 远山到近山:雾白、石绿、石青、墨,四层由远及近依次展开 -->
    <path
      class="mountain-layer layer-1"
      d="M0 360 L0 296 C90 258 190 244 300 262 C420 282 470 226 590 236 C710 246 770 210 880 224 C990 238 1090 240 1200 226 L1200 360 Z"
      fill="#dde5e2"
    />
    <path
      class="mountain-layer layer-2"
      d="M0 360 L0 318 C130 282 240 300 360 288 C500 274 590 258 720 272 C850 286 980 258 1200 270 L1200 360 Z"
      fill="#9db8a4"
    />
    <path
      class="mountain-layer layer-3"
      d="M0 360 L0 336 C160 306 300 322 460 312 C640 300 780 296 920 308 C1060 320 1140 306 1200 300 L1200 360 Z"
      fill="#4e7791"
    />
    <path
      class="mountain-layer layer-4"
      d="M0 360 L0 350 C220 334 420 342 640 334 C860 326 1040 336 1200 330 L1200 360 Z"
      fill="#22303a"
    />
  </svg>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    /** 首屏启用编排:山峦由远及近展卷、红日落印 */
    orchestrated?: boolean
  }>(),
  { orchestrated: false },
)
</script>

<style scoped>
.brand-mountains {
  display: block;
  width: 100%;
  height: 100%;
}

/* 仅首屏画卷播一次编排,其余水印保持静态 */
.is-orchestrated .mountain-sun {
  transform-box: fill-box;
  transform-origin: center;
  animation: seal-drop 0.9s var(--ease-seal) 0.12s both;
}

.is-orchestrated .mountain-layer {
  animation: layer-rise 1.1s var(--ease-scroll) both;
}

.is-orchestrated .layer-1 {
  animation-delay: 0.02s;
}
.is-orchestrated .layer-2 {
  animation-delay: 0.14s;
}
.is-orchestrated .layer-3 {
  animation-delay: 0.26s;
}
.is-orchestrated .layer-4 {
  animation-delay: 0.38s;
}

@keyframes seal-drop {
  from {
    opacity: 0;
    transform: scale(1.5);
  }
  to {
    opacity: 0.85;
    transform: scale(1);
  }
}

@keyframes layer-rise {
  from {
    opacity: 0;
    transform: translateY(26px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .is-orchestrated .mountain-sun,
  .is-orchestrated .mountain-layer {
    animation: none;
  }
}
</style>
