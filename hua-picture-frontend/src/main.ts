import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import Antd from 'ant-design-vue'
import 'ant-design-vue/dist/reset.css'
import './assets/main.css'
import { vMagnetic, vPointerGlow, vReveal } from './directives/motion'

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(Antd)
app.directive('reveal', vReveal)
app.directive('pointer-glow', vPointerGlow)
app.directive('magnetic', vMagnetic)

app.mount('#app')
