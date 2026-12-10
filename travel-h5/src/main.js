import { createApp } from 'vue'
import Vant, { Tabbar, TabbarItem,NavBar  } from 'vant'
import 'vant/lib/index.css'
// import './style.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)
app.use(Vant)
app.use(router)
app.use(Tabbar);
app.use(TabbarItem);
app.use(NavBar);
app.mount('#app')
