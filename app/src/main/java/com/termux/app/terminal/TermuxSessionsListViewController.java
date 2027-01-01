package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.theme.ThemeUtils;
import com.termux.terminal.TerminalSession;

import java.io.File;
import java.util.List;

public class TermuxSessionsListViewController extends ArrayAdapter<TermuxSession> implements AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener {

    final TermuxActivity mActivity;

    private File mLocalWattsExecutable;

    final StyleSpan boldSpan = new StyleSpan(Typeface.BOLD);
    final StyleSpan italicSpan = new StyleSpan(Typeface.ITALIC);

    public TermuxSessionsListViewController(TermuxActivity activity, List<TermuxSession> sessionList) {
        super(activity.getApplicationContext(), R.layout.item_terminal_sessions_list, sessionList);
        this.mActivity = activity;
    }

    @SuppressLint("SetTextI18n")
    @NonNull
    @Override
    public View getView(int position, View convertView, @NonNull ViewGroup parent) {
        View sessionRowView = convertView;
        if (sessionRowView == null) {
            LayoutInflater inflater = mActivity.getLayoutInflater();
            sessionRowView = inflater.inflate(R.layout.item_terminal_sessions_list, parent, false);
        }

        TextView sessionTitleView = sessionRowView.findViewById(R.id.session_title);

        View closeButton = sessionRowView.findViewById(R.id.session_close);

        TerminalSession sessionAtRow = getItem(position).getTerminalSession();
        // The row can be a recycled one.
        closeButton.setVisibility(sessionAtRow == null ? View.GONE : View.VISIBLE);
        if (sessionAtRow == null) {
            sessionTitleView.setText("null session");
            return sessionRowView;
        }
        // Bound to the session and not the position, which changes when another session is closed.
        closeButton.setOnClickListener(v -> mActivity.getTermuxTerminalSessionClient().closeSession(sessionAtRow));

        String name = sessionAtRow.mSessionName;
        String sessionTitle = sessionAtRow.getTitle();

        // Read once, since it is loaded from termux.properties.
        if (mLocalWattsExecutable == null)
            mLocalWattsExecutable = new LauncherSettings(mActivity)
                .resolveLocalExecutable(LauncherSettings.readLocalExecutableProperty());
        TermuxService service = mActivity.getTermuxService();
        SessionKind kind = service != null && service.getWattsWorkspace().manages(sessionAtRow) ? SessionKind.CLI :
            SessionKind.of(getItem(position).getExecutionCommand(), mLocalWattsExecutable);
        sessionTitleView.setCompoundDrawablesRelativeWithIntrinsicBounds(kind.getIcon(), 0, 0, 0);

        String numberPart = SessionKind.isDefaultShellName(name) ? "" : "[" + (position + 1) + "] ";
        String sessionNamePart = (TextUtils.isEmpty(name) ? "" : name);
        String sessionTitlePart = (TextUtils.isEmpty(sessionTitle) ? "" : ((sessionNamePart.isEmpty() ? "" : "\n") + sessionTitle));

        String fullSessionTitle = numberPart + sessionNamePart + sessionTitlePart;
        SpannableString fullSessionTitleStyled = new SpannableString(fullSessionTitle);
        fullSessionTitleStyled.setSpan(boldSpan, 0, numberPart.length() + sessionNamePart.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        fullSessionTitleStyled.setSpan(italicSpan, numberPart.length() + sessionNamePart.length(), fullSessionTitle.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        sessionTitleView.setText(fullSessionTitleStyled);
        closeButton.setContentDescription(mActivity.getString(R.string.action_close_session_description,
            (numberPart + sessionNamePart).trim()));

        boolean sessionRunning = sessionAtRow.isRunning();

        if (sessionRunning) {
            sessionTitleView.setPaintFlags(sessionTitleView.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            sessionTitleView.setPaintFlags(sessionTitleView.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        boolean sessionFailed = !sessionRunning && sessionAtRow.getExitStatus() != 0;
        sessionTitleView.setTextColor(ThemeUtils.getSystemAttrColor(mActivity,
            sessionFailed ? R.attr.omatermColorError : ThemeUtils.ATTR_TEXT_COLOR_PRIMARY));
        return sessionRowView;
    }

    @Override
    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        TermuxSession clickedSession = getItem(position);
        mActivity.getTermuxTerminalSessionClient().setCurrentSession(clickedSession.getTerminalSession());
        mActivity.getDrawer().closeDrawers();
    }

    @Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
        final TermuxSession selectedSession = getItem(position);
        mActivity.getTermuxTerminalSessionClient().renameSession(selectedSession.getTerminalSession());
        return true;
    }

}
