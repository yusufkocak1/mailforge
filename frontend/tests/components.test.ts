import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import DeliveryChart from '@/components/DeliveryChart.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import ConfirmDialog from '@/components/ui/ConfirmDialog.vue'

const days = [
  { day: '2026-12-15', sent: 10, bounced: 1, deferred: 2 },
  { day: '2026-12-16', sent: 0, bounced: 0, deferred: 0 },
  { day: '2026-12-17', sent: 25, bounced: 0, deferred: 5 }
]

describe('DeliveryChart', () => {
  it('draws one segment per non-zero value', () => {
    const wrapper = mount(DeliveryChart, { props: { days } })
    expect(wrapper.findAll('path')).toHaveLength(5)
  })

  it('offers a table view with every value', async () => {
    const wrapper = mount(DeliveryChart, { props: { days } })
    await wrapper.find('button').trigger('click')
    const cells = wrapper.findAll('tbody tr')
    expect(cells).toHaveLength(3)
    expect(cells[2].text()).toContain('25')
  })
})

describe('StatusBadge', () => {
  it('pairs a label with the status color', () => {
    const wrapper = mount(StatusBadge, { props: { tone: 'danger' }, slots: { default: 'Askıda' } })
    expect(wrapper.text()).toBe('Askıda')
    expect(wrapper.html()).toContain('bg-status-critical')
  })
})

describe('ConfirmDialog', () => {
  it('needs the typed confirmation before it confirms', async () => {
    const wrapper = mount(ConfirmDialog, {
      props: { title: 'Sil', message: 'Emin misiniz?', requireText: 'ornek.com', danger: true },
      attachTo: document.body
    })
    const confirm = () => Array.from(document.querySelectorAll('button')).find((b) => b.textContent?.includes('Onayla'))!
    expect(confirm().hasAttribute('disabled')).toBe(true)
    const input = document.querySelector('input') as HTMLInputElement
    input.value = 'ornek.com'
    input.dispatchEvent(new Event('input'))
    await wrapper.vm.$nextTick()
    expect(confirm().hasAttribute('disabled')).toBe(false)
    wrapper.unmount()
  })
})
