/*
 * Copyright (C) 2014 The CyanogenMod Project
 * Copyright (C) 2023 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.dialer.callrecord.impl;

import android.app.Service;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.net.Uri;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Log;

import com.android.dialer.R;
import com.android.dialer.callrecord.CallRecording;
import com.android.dialer.callrecord.ICallRecorderService;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.text.SimpleDateFormat;
import java.util.Date;

public class CallRecorderService extends Service {
  private static final String TAG = "CallRecorderService";
  private static final int SAMPLE_RATE = 16000;
  private static final int CHANNEL_MASK = AudioFormat.CHANNEL_IN_MONO;
  private static final int ENCODING = AudioFormat.ENCODING_PCM_16BIT;
  private static final int BYTES_PER_SECOND = SAMPLE_RATE * 2;
  private static final int WAV_HEADER_SIZE = 44;
  private static final long MIN_AUDIO_BYTES = BYTES_PER_SECOND / 2;

  private AudioRecord mAudioRecord = null;
  private Thread mWriterThread = null;
  private volatile boolean mCapturing = false;
  private FileOutputStream mOutput = null;
  private volatile long mAudioBytes = 0;
  private CallRecording mCurrentRecording = null;

  private final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyMMdd_HHmmssSSS");

  private final ICallRecorderService.Stub mBinder = new ICallRecorderService.Stub() {
    @Override
    public CallRecording stopRecording() {
      return stopRecordingInternal();
    }

    @Override
    public boolean startRecording(String phoneNumber, long creationTime) {
      return startRecordingInternal(phoneNumber, creationTime);
    }

    @Override
    public boolean isRecording() {
      return mAudioRecord != null;
    }

    @Override
    public CallRecording getActiveRecording() {
      return mCurrentRecording;
    }
  };

  @Override
  public IBinder onBind(Intent intent) {
    return mBinder;
  }

  private int getAudioSource() {
    return getResources().getInteger(R.integer.call_recording_audio_source);
  }

  private synchronized boolean startRecordingInternal(String phoneNumber, long creationTime) {
    if (mAudioRecord != null) {
      stopRecordingInternal();
    }

    if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
        != PackageManager.PERMISSION_GRANTED) {
      Log.w(TAG, "Record audio permission not granted, can't record call");
      return false;
    }

    int minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_MASK, ENCODING);
    int bufferSize = Math.max(minBuffer, BYTES_PER_SECOND / 5) * 2;
    AudioRecord record;
    try {
      record = new AudioRecord.Builder()
          .setContext(this)
          .setAudioSource(getAudioSource())
          .setAudioFormat(new AudioFormat.Builder()
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(CHANNEL_MASK)
              .setEncoding(ENCODING)
              .build())
          .setBufferSizeInBytes(bufferSize)
          .build();
    } catch (UnsupportedOperationException | IllegalArgumentException | SecurityException e) {
      Log.w(TAG, "Could not create audio capture", e);
      return false;
    }
    if (record.getState() != AudioRecord.STATE_INITIALIZED) {
      Log.w(TAG, "Audio capture failed to initialize");
      record.release();
      return false;
    }

    String fileName = generateFilename(phoneNumber);
    Uri uri = getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        CallRecording.generateMediaInsertValues(fileName, creationTime));
    if (uri == null) {
      record.release();
      return false;
    }

    try {
      ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "rw");
      if (pfd == null) {
        throw new IOException("Opening file for URI " + uri + " failed");
      }
      mOutput = new ParcelFileDescriptor.AutoCloseOutputStream(pfd);
      mOutput.write(new byte[WAV_HEADER_SIZE]);
      record.startRecording();
      if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
        throw new IOException("Audio capture did not start");
      }
    } catch (IOException | IllegalStateException | SecurityException e) {
      Log.w(TAG, "Could not start recording", e);
      record.release();
      closeOutput();
      getContentResolver().delete(uri, null, null);
      return false;
    }

    mAudioRecord = record;
    mAudioBytes = 0;
    mCapturing = true;
    final FileOutputStream output = mOutput;
    final int chunk = Math.max(minBuffer, BYTES_PER_SECOND / 10);
    mWriterThread = new Thread(() -> writeAudio(record, output, chunk), "CallRecorderWriter");
    mWriterThread.start();

    long mediaId = Long.parseLong(uri.getLastPathSegment());
    mCurrentRecording = new CallRecording(phoneNumber, creationTime,
        fileName, System.currentTimeMillis(), mediaId);
    return true;
  }

  private void writeAudio(AudioRecord record, FileOutputStream output, int chunk) {
    Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
    byte[] buffer = new byte[chunk];
    while (mCapturing) {
      int read = record.read(buffer, 0, buffer.length);
      if (read > 0) {
        try {
          output.write(buffer, 0, read);
          mAudioBytes += read;
        } catch (IOException e) {
          Log.w(TAG, "Could not write call audio", e);
          return;
        }
      } else if (read < 0) {
        Log.w(TAG, "Audio capture read failed: " + read);
        return;
      }
    }
  }

  private synchronized CallRecording stopRecordingInternal() {
    CallRecording recording = mCurrentRecording;
    if (mAudioRecord == null) {
      return recording;
    }
    mCapturing = false;
    try {
      mAudioRecord.stop();
    } catch (IllegalStateException e) {
      Log.w(TAG, "Audio capture did not stop cleanly", e);
    }
    if (mWriterThread != null) {
      try {
        mWriterThread.join(2000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      mWriterThread = null;
    }
    mAudioRecord.release();
    mAudioRecord = null;

    long audioBytes = mAudioBytes;
    boolean captured = audioBytes >= MIN_AUDIO_BYTES && writeWavHeader(audioBytes);
    closeOutput();

    Uri uri = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, recording.mediaId);
    if (captured) {
      getContentResolver().update(uri, CallRecording.generateCompletedValues(), null, null);
    } else {
      Log.w(TAG, "Discarding call recording with " + audioBytes + " bytes of audio");
      getContentResolver().delete(uri, null, null);
      recording = null;
    }
    mCurrentRecording = null;
    return recording;
  }

  private boolean writeWavHeader(long audioBytes) {
    ByteBuffer header = ByteBuffer.allocate(WAV_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN);
    header.put(new byte[] {'R', 'I', 'F', 'F'});
    header.putInt((int) (audioBytes + WAV_HEADER_SIZE - 8));
    header.put(new byte[] {'W', 'A', 'V', 'E', 'f', 'm', 't', ' '});
    header.putInt(16);
    header.putShort((short) 1);
    header.putShort((short) 1);
    header.putInt(SAMPLE_RATE);
    header.putInt(BYTES_PER_SECOND);
    header.putShort((short) 2);
    header.putShort((short) 16);
    header.put(new byte[] {'d', 'a', 't', 'a'});
    header.putInt((int) audioBytes);
    header.flip();
    try {
      FileChannel channel = mOutput.getChannel();
      channel.write(header, 0);
      channel.force(true);
      return true;
    } catch (IOException e) {
      Log.w(TAG, "Could not finish call recording", e);
      return false;
    }
  }

  private void closeOutput() {
    if (mOutput != null) {
      try {
        mOutput.close();
      } catch (IOException e) {
        Log.w(TAG, "Could not close recording file", e);
      }
      mOutput = null;
    }
  }

  private String generateFilename(String number) {
    String timestamp = DATE_FORMAT.format(new Date());

    if (TextUtils.isEmpty(number)) {
      number = "unknown";
    }

    return number + "_" + timestamp + ".wav";
  }

  public static boolean isEnabled(Context context) {
    return context.getResources().getBoolean(R.bool.call_recording_enabled);
  }
}
