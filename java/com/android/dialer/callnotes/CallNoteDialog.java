/*
 * SPDX-FileCopyrightText: 2026 LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.dialer.callnotes;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import com.android.dialer.R;

public final class CallNoteDialog {

  private static final int[] TAGS = {
    CallNotes.TAG_WORK,
    CallNotes.TAG_PERSONAL,
    CallNotes.TAG_FAMILY,
    CallNotes.TAG_IMPORTANT,
    CallNotes.TAG_DELIVERY,
    CallNotes.TAG_FOLLOW_UP
  };

  private CallNoteDialog() {}

  public static void show(Context context, String number, CharSequence title, Runnable onSaved) {
    View view = LayoutInflater.from(context).inflate(R.layout.call_note_dialog, null);
    RadioGroup tagGroup = view.findViewById(R.id.call_note_tags);
    EditText text = view.findViewById(R.id.call_note_text);

    int currentTag = CallNotes.getTag(context, number);
    LayoutInflater inflater = LayoutInflater.from(context);
    for (int tag : TAGS) {
      RadioButton button =
          (RadioButton) inflater.inflate(R.layout.call_note_tag, tagGroup, false);
      button.setId(View.generateViewId());
      button.setTag(tag);
      button.setText(CallNotes.getTagLabel(tag));
      tagGroup.addView(button);
      if (tag == currentTag) {
        button.setChecked(true);
      }
      button.setOnClickListener(v -> {
        if (v.getTag() != null && v.isSelected()) {
          tagGroup.clearCheck();
        }
        for (int i = 0; i < tagGroup.getChildCount(); i++) {
          View child = tagGroup.getChildAt(i);
          child.setSelected(((RadioButton) child).isChecked());
        }
      });
      button.setSelected(tag == currentTag);
    }
    text.setText(CallNotes.getText(context, number));
    text.setSelection(text.getText().length());

    new AlertDialog.Builder(context)
        .setTitle(title)
        .setView(view)
        .setPositiveButton(R.string.call_note_save, (dialog, which) -> {
          int tag = CallNotes.TAG_NONE;
          View checked = tagGroup.findViewById(tagGroup.getCheckedRadioButtonId());
          if (checked != null && checked.getTag() instanceof Integer) {
            tag = (Integer) checked.getTag();
          }
          CallNotes.save(context, number, tag, text.getText().toString().trim());
          onSaved.run();
        })
        .setNeutralButton(R.string.call_note_clear, (dialog, which) -> {
          CallNotes.save(context, number, CallNotes.TAG_NONE, "");
          onSaved.run();
        })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }
}
