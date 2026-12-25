<template>
  <!-- 全视口宽的青绿底景:层峦贯穿左右边带,两侧再补淡墨枝影与雾带,填掉空白 -->
  <div class="explore-backdrop" aria-hidden="true">
    <div class="wash wash-jade" />
    <div class="wash wash-azure" />
    <div class="wash wash-mist" />
    <div class="wash wash-warm" />

    <svg
      class="backdrop-scenery"
      viewBox="0 0 1200 2600"
      preserveAspectRatio="none"
      xmlns="http://www.w3.org/2000/svg"
    >
      <defs>
        <linearGradient id="ridge-far" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#9db8a4" stop-opacity="0.34" />
          <stop offset="100%" stop-color="#9db8a4" stop-opacity="0.04" />
        </linearGradient>
        <linearGradient id="ridge-mid" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#4e7791" stop-opacity="0.26" />
          <stop offset="100%" stop-color="#4e7791" stop-opacity="0.03" />
        </linearGradient>
        <linearGradient id="ridge-near" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="#22303a" stop-opacity="0.16" />
          <stop offset="100%" stop-color="#22303a" stop-opacity="0.02" />
        </linearGradient>
        <linearGradient id="mist-band" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#ffffff" stop-opacity="0" />
          <stop offset="50%" stop-color="#ffffff" stop-opacity="0.75" />
          <stop offset="100%" stop-color="#ffffff" stop-opacity="0" />
        </linearGradient>
      </defs>

      <path
        d="M0 420 C140 330 260 356 400 300 C540 244 660 310 800 268 C960 220 1080 286 1200 246 L1200 620 L0 620 Z"
        fill="url(#ridge-far)"
      />
      <path
        d="M0 510 C180 430 320 470 480 410 C640 350 780 420 940 372 C1060 336 1140 390 1200 366 L1200 760 L0 760 Z"
        fill="url(#ridge-mid)"
      />
      <ellipse cx="600" cy="520" rx="660" ry="62" fill="url(#mist-band)" />

      <path
        d="M0 1040 C160 950 280 1000 440 920 C600 840 720 940 880 870 C1020 808 1120 880 1200 840 L1200 1280 L0 1280 Z"
        fill="url(#ridge-far)"
      />
      <path
        d="M0 1180 C200 1090 340 1140 500 1060 C680 968 820 1070 980 1010 C1100 966 1160 1020 1200 996 L1200 1460 L0 1460 Z"
        fill="url(#ridge-mid)"
      />
      <path
        d="M0 1330 C220 1250 380 1300 560 1230 C760 1150 920 1250 1080 1190 C1140 1166 1180 1190 1200 1176 L1200 1620 L0 1620 Z"
        fill="url(#ridge-near)"
      />
      <ellipse cx="600" cy="1260" rx="680" ry="72" fill="url(#mist-band)" />

      <path
        d="M0 1860 C170 1770 300 1830 460 1750 C620 1670 760 1770 920 1700 C1050 1644 1140 1710 1200 1676 L1200 2140 L0 2140 Z"
        fill="url(#ridge-far)"
      />
      <path
        d="M0 2020 C210 1930 360 1990 540 1900 C720 1810 880 1920 1040 1850 C1120 1816 1170 1850 1200 1830 L1200 2380 L0 2380 Z"
        fill="url(#ridge-mid)"
      />
      <path
        d="M0 2220 C240 2140 420 2200 620 2120 C820 2040 980 2140 1200 2060 L1200 2600 L0 2600 Z"
        fill="url(#ridge-near)"
      />
      <ellipse cx="600" cy="2080" rx="680" ry="80" fill="url(#mist-band)" />
    </svg>

    <!-- 左侧边带:淡墨垂枝 + 石绿晕染 + 远山 -->
    <div class="side-band side-left">
      <div class="side-wash" />
      <svg class="side-art" viewBox="0 0 240 1200" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="side-branch" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#22303a" stop-opacity="0.36" />
            <stop offset="100%" stop-color="#4e7791" stop-opacity="0.1" />
          </linearGradient>
          <linearGradient id="side-hill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#9db8a4" stop-opacity="0.34" />
            <stop offset="100%" stop-color="#9db8a4" stop-opacity="0.02" />
          </linearGradient>
        </defs>
        <!-- 垂枝与叶:轻描几笔,不抢画面 -->
        <path
          d="M-20 60 C60 110 120 170 150 260 C172 326 160 400 190 470"
          fill="none"
          stroke="url(#side-branch)"
          stroke-width="2"
        />
        <path
          d="M86 148 C110 128 138 128 152 146 C132 160 106 164 86 148 Z"
          fill="#9db8a4"
          opacity="0.34"
        />
        <path
          d="M132 218 C158 208 180 218 190 240 C164 244 142 238 132 218 Z"
          fill="#4e7791"
          opacity="0.28"
        />
        <path
          d="M150 300 C128 296 110 306 100 326 C124 330 144 322 150 300 Z"
          fill="#9db8a4"
          opacity="0.3"
        />
        <path
          d="M176 392 C198 380 220 388 232 408 C210 414 188 410 176 392 Z"
          fill="#4e7791"
          opacity="0.24"
        />
        <!-- 中段淡墨远山与雾 -->
        <path
          d="M0 740 C70 690 130 712 200 660 C230 638 280 650 240 780 L0 820 Z"
          fill="url(#side-hill)"
        />
        <ellipse cx="120" cy="760" rx="180" ry="26" fill="#ffffff" opacity="0.55" />
        <!-- 下段一丛水草 -->
        <path
          d="M40 1200 C56 1080 88 1010 120 940 M72 1200 C84 1110 118 1050 158 1000 M18 1200 C28 1120 52 1060 76 1020"
          fill="none"
          stroke="#4e7791"
          stroke-width="1.6"
          opacity="0.22"
        />
      </svg>
    </div>

    <!-- 右侧边带:斜出的墨枝 + 雾带 + 层峦,与左侧不对称 -->
    <div class="side-band side-right">
      <div class="side-wash" />
      <svg class="side-art" viewBox="0 0 240 1200" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="side-hill-right" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#4e7791" stop-opacity="0.3" />
            <stop offset="100%" stop-color="#4e7791" stop-opacity="0.02" />
          </linearGradient>
        </defs>
        <path
          d="M260 420 C190 460 140 520 112 600 C92 660 76 720 44 780"
          fill="none"
          stroke="#22303a"
          stroke-width="1.8"
          opacity="0.26"
        />
        <path
          d="M150 505 C126 492 102 500 90 520 C114 528 138 524 150 505 Z"
          fill="#9db8a4"
          opacity="0.32"
        />
        <path
          d="M112 596 C134 584 158 592 170 612 C146 620 124 614 112 596 Z"
          fill="#4e7791"
          opacity="0.26"
        />
        <path
          d="M78 706 C56 700 38 712 30 732 C52 738 72 728 78 706 Z"
          fill="#9db8a4"
          opacity="0.3"
        />
        <path
          d="M0 940 C60 880 120 910 180 850 C210 820 230 840 240 830 L240 1100 L0 1100 Z"
          fill="url(#side-hill-right)"
        />
        <ellipse cx="120" cy="960" rx="180" ry="30" fill="#ffffff" opacity="0.5" />
        <path
          d="M200 1200 C184 1090 156 1020 128 950 M228 1200 C214 1110 184 1050 148 1000"
          fill="none"
          stroke="#22303a"
          stroke-width="1.4"
          opacity="0.18"
        />
      </svg>
    </div>

    <div class="paper-grain" />
  </div>
</template>

<style scoped>
/* 扩到全视口宽:1120px 版心两侧的空白也纳入画卷 */
.explore-backdrop {
  position: absolute;
  top: 56px;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 100vw;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
  background: linear-gradient(
    180deg,
    rgba(247, 246, 241, 0.82) 0%,
    rgba(247, 246, 241, 0.62) 26%,
    rgba(247, 246, 241, 0.55) 58%,
    rgba(247, 246, 241, 0.62) 82%,
    rgba(247, 246, 241, 0.72) 100%
  );
}

.wash {
  position: fixed;
  border-radius: 50%;
  filter: blur(70px);
}

.wash-jade {
  top: 4%;
  left: -10%;
  width: 62%;
  height: 520px;
  background: rgba(157, 184, 164, 0.36);
}

.wash-azure {
  top: 22%;
  right: -10%;
  width: 60%;
  height: 620px;
  background: rgba(78, 119, 145, 0.24);
}

.wash-mist {
  top: 52%;
  left: -8%;
  width: 66%;
  height: 680px;
  background: rgba(46, 95, 143, 0.16);
}

.wash-warm {
  bottom: 6%;
  right: -6%;
  width: 52%;
  height: 560px;
  background: rgba(176, 122, 79, 0.14);
}

.backdrop-scenery {
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
}

/* 两侧边带:宽度恰好等于视口到 1120px 版心的距离,不会压到照片 */
.side-band {
  position: absolute;
  top: 56px;
  bottom: 0;
  width: max(0px, calc((100vw - var(--page-wide)) / 2));
  overflow: hidden;
}

.side-left {
  left: 0;
}

.side-right {
  right: 0;
}

.side-wash {
  position: fixed;
  inset: 0;
}

.side-left .side-wash {
  background: linear-gradient(
    90deg,
    rgba(157, 184, 164, 0.22) 0%,
    rgba(221, 229, 226, 0.12) 55%,
    transparent 100%
  );
}

.side-right .side-wash {
  background: linear-gradient(
    270deg,
    rgba(78, 119, 145, 0.18) 0%,
    rgba(221, 229, 226, 0.1) 55%,
    transparent 100%
  );
}

.side-art {
  position: fixed;
  inset: 0;
  width: 100%;
  height: 100%;
}

/* 宣纸纤维颗粒 */
.paper-grain {
  position: fixed;
  inset: 0;
  opacity: 0.55;
  background-image:
    radial-gradient(rgba(34, 48, 58, 0.06) 0.7px, transparent 0.7px),
    radial-gradient(rgba(255, 255, 255, 0.5) 0.6px, transparent 0.6px);
  background-size: 14px 14px, 19px 19px;
  background-position: 0 0, 7px 9px;
}

@media (max-width: 1180px) {
  .side-band {
    display: none;
  }
}
</style>
