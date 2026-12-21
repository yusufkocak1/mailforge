<script setup lang="ts">
import { reactive, ref } from 'vue'
import QRCode from 'qrcode'
import { authApi } from '@/api/endpoints'
import type { TotpSetup } from '@/api/types'
import PageHeader from '@/components/ui/PageHeader.vue'
import UiButton from '@/components/ui/UiButton.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import CopyField from '@/components/ui/CopyField.vue'
import ThemePicker from '@/components/ThemePicker.vue'
import { useAuth } from '@/composables/useAuth'
import { useToast } from '@/composables/useToast'

const auth = useAuth()
const toast = useToast()

const passwordForm = reactive({ current: '', next: '', saving: false })
const totp = ref<TotpSetup | null>(null)
const qr = ref('')
const code = ref('')
const busy = ref(false)

async function changePassword() {
  passwordForm.saving = true
  try {
    await authApi.changePassword(passwordForm.current, passwordForm.next)
    toast.success('Şifreniz değiştirildi.')
    passwordForm.current = ''
    passwordForm.next = ''
  } catch (e) {
    toast.error(e)
  } finally {
    passwordForm.saving = false
  }
}

async function startTotp() {
  busy.value = true
  try {
    totp.value = await authApi.totpSetup()
    qr.value = await QRCode.toDataURL(totp.value.otpAuthUri, { margin: 1, width: 192 })
  } catch (e) {
    toast.error(e)
  } finally {
    busy.value = false
  }
}

async function confirmTotp(enable: boolean) {
  busy.value = true
  try {
    if (enable) await authApi.totpEnable(code.value)
    else await authApi.totpDisable(code.value)
    await auth.refresh()
    toast.success(enable ? 'İki adımlı doğrulama açıldı.' : 'İki adımlı doğrulama kapatıldı.')
    totp.value = null
    code.value = ''
  } catch (e) {
    toast.error(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <PageHeader title="Hesabım" :description="auth.user.value?.email" />

  <section class="card mb-6">
    <h2 class="section-title">Tema</h2>
    <p class="mt-1 text-sm text-gray-500">Tercihin bu tarayıcıda saklanır. Varsayılan sıcak Kiremit temasıdır; serin temalardan İndigo PostForge ile aynıdır.</p>
    <div class="mt-4"><ThemePicker /></div>
  </section>

  <div class="grid gap-6 lg:grid-cols-2">
    <section class="card p-6">
      <h2 class="section-title">Şifre</h2>
      <form class="mt-4 space-y-4" @submit.prevent="changePassword">
        <div><label class="label" for="cur">Mevcut şifre</label><input id="cur" v-model="passwordForm.current" type="password" autocomplete="current-password" class="input" required /></div>
        <div>
          <label class="label" for="new">Yeni şifre</label>
          <input id="new" v-model="passwordForm.next" type="password" minlength="10" autocomplete="new-password" class="input" required />
          <p class="hint">En az 10 karakter.</p>
        </div>
        <UiButton type="submit" :loading="passwordForm.saving">Şifreyi değiştir</UiButton>
      </form>
    </section>

    <section class="card p-6">
      <div class="flex items-center justify-between">
        <h2 class="section-title">İki adımlı doğrulama</h2>
        <StatusBadge :tone="auth.user.value?.totpEnabled ? 'success' : 'neutral'">{{ auth.user.value?.totpEnabled ? 'Açık' : 'Kapalı' }}</StatusBadge>
      </div>
      <p class="mt-1 text-sm text-gray-500">Girişte şifrenin yanında doğrulama uygulamasındaki (Google Authenticator, 1Password, Authy) kod istenir. Yönetici hesaplarında önerilir.</p>

      <div v-if="!auth.user.value?.totpEnabled && !totp" class="mt-5">
        <UiButton icon="shield" :loading="busy" @click="startTotp">Kurulumu başlat</UiButton>
      </div>

      <form v-else class="mt-5 space-y-4" @submit.prevent="confirmTotp(!auth.user.value?.totpEnabled)">
        <div v-if="totp" class="flex flex-col gap-4 sm:flex-row sm:items-start">
          <img :src="qr" alt="Doğrulama uygulaması için QR kodu" class="h-40 w-40 rounded-lg ring-1 ring-gray-200" />
          <div class="min-w-0 flex-1 space-y-2 text-sm text-gray-600">
            <p>QR kodu uygulamanızla tarayın ya da anahtarı elle girin.</p>
            <CopyField label="Anahtar" :value="totp.secret" multiline />
          </div>
        </div>
        <div>
          <label class="label" for="code">6 haneli kod</label>
          <input id="code" v-model="code" inputmode="numeric" maxlength="6" autocomplete="one-time-code" class="input w-40 text-center font-mono tracking-[0.4em]" required />
        </div>
        <UiButton type="submit" :variant="auth.user.value?.totpEnabled ? 'danger' : 'primary'" :loading="busy">
          {{ auth.user.value?.totpEnabled ? 'Kapat' : 'Doğrula ve aç' }}
        </UiButton>
      </form>
    </section>
  </div>
</template>
