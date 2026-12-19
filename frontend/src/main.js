import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css'
import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import { connectSessionEvents } from './router/sessionEvents'

const app = createApp(App)

app.use(createPinia())
connectSessionEvents(router)
app.use(router)

app.mount('#app')
