import { createApp } from 'vue'
import Vant from 'vant'
import 'vant/lib/index.css'
// import './style.css'
import App from './App.vue'
import pinia from './stores'
import router from './router'

const app = createApp(App)
app.use(pinia)
app.use(Vant)
app.use(router)
app.mount('#app')
