                        recorder.release()
                    }
                } catch (ignored: Exception) {
                    Log.w(TAG, "Error releasing AudioRecord", ignored)
                }
                audioRecord = null
                try {
                    stream?.release()
                } catch (ignored: Exception) {
                    Log.w(TAG, "Error releasing stream", ignored)
                }
                try {
                    spotter?.release()
                } catch (ignored: Exception) {
                    Log.w(TAG, "Error releasing KeywordSpotter", ignored)
                }
                spotter = null
                Log.i(TAG, "Wake-word listening stopped")
            }
        }
    }

    @Synchronized
    fun stop() {
        running.set(false)
        try {
            audioRecord?.let { recorder ->
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    recorder.stop()
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Error stopping microphone", error)
        }
    }

    fun isRunning(): Boolean = running.get()
}
