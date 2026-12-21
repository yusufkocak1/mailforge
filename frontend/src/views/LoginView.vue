<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import BrandMark from '@/components/BrandMark.vue'
import UiButton from '@/components/ui/UiButton.vue'
import Icon from '@/components/Icon.vue'
import { ApiError } from '@/api/client'
import { useAuth } from '@/composables/useAuth'
import { useTheme } from '@/composables/useTheme'
import { errorMessage } from '@/composables/useToast'

const auth = useAuth()
const theme = useTheme()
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
  { icon: 'shield', title: 'DKIM, SPF ve DMARC hazır', text: 'Alan adını ekle, kayıtları kopyala, tek tıkla doğrula.' },
  { icon: 'key', title: 'Uygulamaya özel SMTP', text: 'Her uygulamaya ayrı kimlik, ayrı limit, ayrı kayıt.' },
  { icon: 'inbox', title: 'Kurumsal posta kutuları', text: 'Thunderbird ya da telefondan IMAP ile güvenli erişim.' }
]
</script>

<template>
  <div class="flex min-h-screen bg-gray-50">
    <div class="brand-panel relative hidden w-[46%] max-w-2xl flex-col justify-between overflow-hidden p-12 lg:flex">
      <div class="aurora pointer-events-none absolute inset-0 opacity-90" />
      <div
        class="pointer-events-none absolute inset-0 opacity-[0.07]"
        style="background-image: linear-gradient(#fff 1px, transparent 1px), linear-gradient(90deg, #fff 1px, transparent 1px); background-size: 48px 48px"
      />

      <div class="relative"><BrandMark inverted /></div>

      <div class="relative">
        <h2 class="max-w-md text-[38px] font-bold leading-[1.15] tracking-tight text-[#fff]">
          Kurumsal e-postanız,
          <span class="bg-clip-text text-transparent" :style="{ backgroundImage: `linear-gradient(100deg, ${theme.accent.value.panelText}, ${theme.accent.value.panelMuted})` }">kendi sunucunuzda</span>.
        </h2>
        <p class="mt-4 max-w-md text-[15px] leading-relaxed" style="color: var(--panel-text)">
          Gönderim, gelen kutusu ve teslim edilebilirlik tek panelde. Her ayar ve her kayıt kendi altyapınızda kalır.
        </p>
        <div class="mt-10 space-y-4">
          <div v-for="item in highlights" :key="item.title" class="flex items-start gap-3.5">
            <span class="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl" style="background: rgba(255, 255, 255, 0.12)">
              <Icon :name="item.icon" class="h-[18px] w-[18px]" style="color: var(--panel-text)" />
            </span>
            <div>
              <div class="text-sm font-semibold text-[#fff]">{{ item.title }}</div>
              <div class="text-[13px]" style="color: var(--panel-muted)">{{ item.text }}</div>
            </div>
          </div>
        </div>
      </div>

      <div class="relative text-xs" style="color: var(--panel-muted)">
        © {{ new Date().getFullYear() }} MailForge — TLS zorunlu, şifreler yalnız özet olarak saklanır.
      </div>
    </div>

    <div class="relative flex flex-1 items-center justify-center p-6">
      <div class="grid-pattern pointer-events-none absolute inset-0 lg:hidden" />
      <button class="icon-btn absolute right-5 top-5" :title="theme.label()" :aria-label="theme.label()" @click="theme.cycle()">
        <Icon :name="theme.icon()" class="h-[18px] w-[18px]" />
      </button>

      <div class="relative w-full max-w-sm animate-fade-up">
        <div class="mb-8 lg:hidden"><BrandMark /></div>
        <h1 class="text-[28px] font-bold tracking-tight text-gray-900">{{ needsTotp ? 'İki adımlı doğrulama' : 'Tekrar hoş geldin' }}</h1>
        <p class="mt-1.5 text-sm text-gray-500">
          {{ needsTotp ? 'Doğrulama uygulamandaki 6 haneli kodu gir.' : 'Kuruluş hesabınla panele giriş yap.' }}
        </p>

        <form class="mt-8 space-y-4" @submit.prevent="submit">
          <template v-if="!needsTotp">
            <div>
              <label class="label" for="email">E-posta</label>
              <input id="email" v-model="email" type="email" autocomplete="username" required class="input" placeholder="ornek@sirket.com" />
            </div>
            <div>
              <label class="label" for="password">Şifre</label>
              <input id="password" v-model="password" type="password" autocomplete="current-password" required class="input" placeholder="••••••••" />
            </div>
          </template>
          <div v-else>
            <label class="label" for="totp">Doğrulama kodu</label>
            <input id="totp" v-model="totpCode" inputmode="numeric" autocomplete="one-time-code" maxlength="6" required class="input text-center font-mono text-lg tracking-[0.5em]" autofocus />
          </div>

          <div v-if="error" class="alert-error" role="alert">
            <Icon name="alert" class="h-5 w-5 shrink-0" />
            <span>{{ error }}</span>
          </div>

          <UiButton type="submit" :loading="loading" class="w-full">{{ needsTotp ? 'Doğrula' : 'Giriş yap' }}</UiButton>
          <button v-if="needsTotp" type="button" class="link w-full text-center text-sm" @click="needsTotp = false; totpCode = ''">Geri dön</button>
        </form>
      </div>
    </div>
  </div>
</template>
