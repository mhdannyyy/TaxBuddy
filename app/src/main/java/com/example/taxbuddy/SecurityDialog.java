package com.example.taxbuddy;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

public final class SecurityDialog extends DialogFragment {
    private TextInputLayout current, replacement, confirm;
    private boolean deleting;
    private AccountWork work;

    static SecurityDialog create(boolean delete) {
        SecurityDialog dialog = new SecurityDialog();
        Bundle args = new Bundle();
        args.putBoolean("delete", delete);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        deleting = requireArguments().getBoolean("delete");
        work = new ViewModelProvider(this).get(AccountWork.class);
        ScrollView scroll = new ScrollView(requireContext());
        View fields = getLayoutInflater().inflate(R.layout.dialog_account_password, scroll, false);
        current = fields.findViewById(R.id.currentBox);
        replacement = fields.findViewById(R.id.newBox);
        confirm = fields.findViewById(R.id.confirmBox);
        AccountScreen.clearErrorOnEdit(current);
        AccountScreen.clearErrorOnEdit(replacement);
        AccountScreen.clearErrorOnEdit(confirm);
        if (deleting) {
            replacement.setVisibility(View.GONE);
            confirm.setVisibility(View.GONE);
        }

        scroll.addView(fields);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setBackground(androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.bg_card))
                .setTitle(deleting ? R.string.delete_account : R.string.password_change)
                .setView(scroll)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(deleting ? R.string.delete_account : R.string.save_password, null);
        if (deleting) builder.setMessage(R.string.delete_explanation);
        return builder.create();
    }

    @Override public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> submit());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setAllCaps(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setAllCaps(false);
        if (deleting) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.profile_error));
        busy(work.busy);
        work.result.removeObservers(this);
        work.result.observe(this, value -> {
            if (value == null) return;
            work.consume();
            busy(false);
            if (value == AccountStore.NO_ACCOUNT) { AccountScreen.error(current, R.string.current_incorrect); return; }
            if (value == AccountWork.FAILURE) { AccountScreen.error(current, R.string.try_again); return; }
            ProfileActivity activity = (ProfileActivity) requireActivity();
            dismiss();
            if (deleting) activity.leave(true);
            else activity.message(R.string.password_saved);
        });
    }

    private void submit() {
        if (work.busy) return;
        String old = current.getEditText().getText().toString();
        String next = replacement.getEditText().getText().toString();
        if (old.isEmpty()) { AccountScreen.error(current, R.string.password_required); return; }
        if (!deleting) {
            if (next.length() < 8) { AccountScreen.error(replacement, R.string.password_hint); return; }
            if (next.equals(old)) { AccountScreen.error(replacement, R.string.new_different); return; }
            if (!next.contentEquals(confirm.getEditText().getText())) {
                AccountScreen.error(confirm, R.string.password_mismatch); return;
            }
        }
        AccountStore store = AccountStore.get(requireContext());
        String id = store.session();
        boolean delete = deleting;
        busy(true);
        work.start(() -> {
            boolean ok = store.secureChange(id, old, delete ? null : next);
            return ok ? AccountStore.SUCCESS : AccountStore.NO_ACCOUNT;
        });
    }

    private void busy(boolean busy) {
        setCancelable(!busy);
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!busy);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!busy);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(busy ? R.string.saving
                : (deleting ? R.string.delete_account : R.string.save_password));
        current.setEnabled(!busy);
        replacement.setEnabled(!busy);
        confirm.setEnabled(!busy);
    }
}
