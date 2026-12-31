import { ref } from 'vue'

import { synthesizeAiSpeech, transcribeAiAudio, type AiVoice } from '@/api/endpoints/ai'
import { startRecording, type Recording } from '@/utils/aiVoiceRecorder'
import { useToast } from '@/composables/useToast'

export function useAiVoice() {
  const toast = useToast()
  const microphone = ref<'idle' | 'starting' | 'recording' | 'transcribing'>('idle')
  const reading = ref<number | null>(null)
  let recording: Recording | null = null
  let recognition: AbortController | null = null
  let playback: { handle: AbortController; context: AudioContext } | null = null

  function stopReading(): void {
    const current = playback
    playback = null
    reading.value = null
    current?.handle.abort()
    if (current) void current.context.close().catch(() => {})
  }

  function cancelRecording(): void {
    recording?.cancel()
    recording = null
    recognition?.abort()
    microphone.value = 'idle'
  }

  async function toggleMicrophone(providerId: number | null, append: (text: string) => void): Promise<void> {
    if (microphone.value === 'starting' || microphone.value === 'transcribing') {
      cancelRecording()
      return
    }
    if (recording) {
      const previous = recording
      recording = null
      const handle = new AbortController()
      recognition = handle
      microphone.value = 'transcribing'
      try {
        const audio = await previous.stop()
        if (audio) {
          const text = await transcribeAiAudio(audio, providerId, handle.signal)
          if (!handle.signal.aborted && text.trim()) append(text.trim())
        }
      } catch (error) {
        if (!handle.signal.aborted) toast.error(error instanceof Error ? error.message : '语音识别失败')
      } finally {
        if (recognition === handle) {
          recognition = null
          microphone.value = 'idle'
        }
      }
      return
    }

    stopReading()
    microphone.value = 'starting'
    const handle = new AbortController()
    recognition = handle
    try {
      const result = await startRecording(() => { void toggleMicrophone(providerId, append) })
      if (handle.signal.aborted) result.cancel()
      else {
        recording = result
        microphone.value = 'recording'
      }
    } catch {
      if (!handle.signal.aborted) {
        microphone.value = 'idle'
        toast.error('无法访问麦克风，请检查浏览器授权')
      }
    } finally {
      if (recognition === handle) recognition = null
    }
  }

  async function toggleReading(id: number, text: string, providerId: number | null, voice: AiVoice): Promise<void> {
    const alreadyReading = reading.value === id
    stopReading()
    if (alreadyReading) return
    const handle = new AbortController()

    try {
      const rate = 24000
      const context = new AudioContext({ sampleRate: rate })
      playback = { handle, context }
      reading.value = id
      await context.resume()
      const reader = (await synthesizeAiSpeech(text, providerId, voice, handle.signal)).getReader()
      handle.signal.addEventListener('abort', () => { void reader.cancel().catch(() => {}) }, { once: true })
      let nextTime = 0
      let previousByte: number | undefined
      let source: AudioBufferSourceNode | undefined

      for (;;) {
        const { done, value } = await reader.read()
        if (done || handle.signal.aborted) break
        const bytes = previousByte === undefined ? value : new Uint8Array(value.length + 1)
        if (previousByte !== undefined) {
          bytes[0] = previousByte
          bytes.set(value, 1)
        }
        const length = bytes.length >> 1
        previousByte = bytes.length % 2 ? bytes.at(-1) : undefined
        if (!length) continue
        const buffer = context.createBuffer(1, length, rate)
        const samples = buffer.getChannelData(0)
        const pcm = new DataView(bytes.buffer, bytes.byteOffset, length * 2)
        for (let index = 0; index < length; index++) samples[index] = pcm.getInt16(index * 2, true) / 32768
        source = context.createBufferSource()
        source.buffer = buffer
        source.connect(context.destination)
        nextTime = Math.max(nextTime, context.currentTime + (nextTime === 0 ? 0.1 : 0))
        source.start(nextTime)
        nextTime += buffer.duration
      }

      if (source && !handle.signal.aborted) {
        const delay = Math.max(0, nextTime - context.currentTime) * 1000
        await new Promise<void>((resolve) => {
          const timer = window.setTimeout(resolve, delay)
          handle.signal.addEventListener('abort', () => { window.clearTimeout(timer); resolve() }, { once: true })
        })
      }
    } catch (error) {
      if (!handle.signal.aborted) toast.error(error instanceof Error ? error.message : '朗读失败')
    } finally {
      if (playback?.handle === handle) stopReading()
    }
  }

  return { microphone, reading, toggleMicrophone, toggleReading, stopReading, cancelRecording }
}
