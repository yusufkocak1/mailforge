<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BrandMark from '@/components/BrandMark.vue'
import UiButton from '@/components/ui/UiButton.vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import { ApiError } from '@/api/client'
import { useAuth } from '@/composables/useAuth'
import { errorMessage } from '@/composables/useToast'

const auth = useAuth()
const route = useRoute()
const router = useRouter()

const email = ref('')
const password = ref('')
const totpCode = ref('')
const needsTotp = ref(false)
const loading = ref(false)
const error = ref('')

async function submit() {
  loading.value = true
  error.value = ''
  try {
    const user = await auth.login(email.value, password.value, needsTotp.value ? totpCode.value : undefined)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : null
    await router.push(redirect ?? (user.role === 'SUPER_ADMIN' ? '/admin/tenants' : '/'))
  } catch (e) {
    if (e instanceof ApiError && e.code === 'TOTP_REQUIRED') {
      needsTotp.value = true
    } else {
      error.value = errorMessage(e)
    }
  } finally {
    loading.value = false
  }
}

const highlights = [
  { icon: 'shield', title: 'DKIM, SPF ve DMARC hazır', text: 'Alan adınızı ekleyin, kayıtları kopyalayın, tek tıkla doğrulayın.' },
  { icon: 'key', title: 'Uygulamaya özel SMTP kimlikleri', text: 'Her uygulamaya ayrı kimlik, ayrı limit ve gönderim kaydı.' },
  { icon: 'inbox', title: 'Kurumsal posta kutuları', text: 'Thunderbird ya da telefonunuzdan IMAP ile güvenli erişim.' }
]
</script>

<template>
  <div class="grid min-h-screen lg:grid-cols-[1.1fr_1fr]">
    <section class="relative hidden overflow-hidden bg-brand-950 px-12 py-10 text-white lg:flex lg:flex-col">
      <div class="pointer-events-none absolute -right-40 -top-40 h-[480px] w-[480px] rounded-full bg-brand-700/30 blur-3xl" />
      <div class="pointer-events-none absolute -bottom-48 -left-32 h-[420px] w-[420px] rounded-full bg-brand-500/10 blur-3xl" />
      <BrandMark inverted />
      <div class="relative my-auto max-w-md">
        <h1 class="text-3xl font-semibold leading-tight tracking-tight">Kurumsal e-postanız, sizin sunucunuzda.</h1>
        <p class="mt-3 text-base leading-7 text-slate-300">
          Gönderim, gelen kutusu ve teslim edilebilirlik tek panelde. Her ayar ve her kayıt kendi altyapınızda kalır.
        </p>
        <ul class="mt-10 space-y-6">
          <li v-for="item in highlights" :key="item.title" class="flex gap-4">
            <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-white/10 ring-1 ring-white/15">
              <AppIcon :name="item.icon" :size="18" />
            </span>
            <div>
              <p class="text-sm font-semibold">{{ item.title }}</p>
              <p class="mt-0.5 text-sm text-slate-400">{{ item.text }}</p>
            </div>
          </li>
        </ul>
      </div>
      <p class="relative text-xs text-slate-500">TLS zorunlu · Şifreler yalnız özet olarak saklanır · Her değişiklik denetim kaydında</p>
    </section>

    <section class="flex items-center justify-center bg-white px-6 py-12">
      <div class="w-full max-w-sm">
        <div class="mb-8 lg:hidden"><BrandMark /></div>
        <h2 class="text-2xl font-semibold tracking-tight text-slate-900">{{ needsTotp ? 'İki adımlı doğrulama' : 'Panele giriş' }}</h2>
        <p class="mt-1.5 text-sm text-slate-500">
          {{ needsTotp ? 'Doğrulama uygulamanızdaki 6 haneli kodu girin.' : 'Kuruluş hesabınızla devam edin.' }}
        </p>

        <form class="mt-8 space-y-5" @submit.prevent="submit">
          <template v-if="!needsTotp">
            <div>
              <label class="mf-label" for="email">E-posta</label>
              <input id="email" v-model="email" type="email" autocomplete="username" required class="mf-input" />
            </div>
            <div>
              <label class="mf-label" for="password">Şifre</label>
              <input id="password" v-model="password" type="password" autocomplete="current-password" required class="mf-input" />
            </div>
          </template>
          <div v-else>
            <label class="mf-label" for="totp">Doğrulama kodu</label>
            <input
              id="totp"
              v-model="totpCode"
              inputmode="numeric"
              autocomplete="one-time-code"
              maxlength="6"
              required
              class="mf-input text-center font-mono text-lg tracking-[0.5em]"
              autofocus
            />
          </div>

          <p v-if="error" class="flex items-center gap-2 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 ring-1 ring-inset ring-red-200" role="alert">
            <AppIcon name="alert" :size="16" /> {{ error }}
          </p>

          <UiButton type="submit" :loading="loading" class="w-full">{{ needsTotp ? 'Doğrula' : 'Giriş yap' }}</UiButton>
          <button v-if="needsTotp" type="button" class="w-full text-center text-sm text-slate-500 hover:text-slate-700" @click="needsTotp = false; totpCode = ''">
            Geri dön
          </button>
        </form>
      </div>
    </section>
  </div>
</template>
