package com.termux.app.terminal;

import android.annotation.SuppressLint;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.DragEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.theme.ThemeUtils;
import com.termux.terminal.TerminalSession;

import java.util.List;

public class TermuxSessionsListViewController extends ArrayAdapter<TermuxSession>
    implements AdapterView.OnItemClickListener, AdapterView.OnItemLongClickListener, View.OnDragListener {

    final TermuxActivity mActivity;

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

        String name = mActivity.getSessionDisplayName(sessionAtRow);
        String sessionTitle = sessionAtRow.getTitle();

        TermuxService service = mActivity.getTermuxService();
        SessionKind kind = service != null && service.getCliWorkspace().manages(sessionAtRow) ? SessionKind.CLI :
            SessionKind.of(getItem(position).getExecutionCommand());
        sessionTitleView.setCompoundDrawablesRelativeWithIntrinsicBounds(kind.getIcon(), 0, 0, 0);

        String title = TextUtils.isEmpty(sessionTitle) || sessionTitle.equals(sessionAtRow.mSessionName) ||
            TextUtils.isEmpty(sessionAtRow.mSessionName) ? "" : "\n" + sessionTitle;
        SpannableString styled = new SpannableString(name + title);
        styled.setSpan(boldSpan, 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (!title.isEmpty())
            styled.setSpan(italicSpan, name.length(), styled.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sessionTitleView.setText(styled);
        closeButton.setContentDescription(mActivity.getString(R.string.action_close_session_description, name));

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

    @SuppressWarnings("deprecation")
    @Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
        TermuxSession session = getItem(position);
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(view);
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ?
            view.startDragAndDrop(null, shadow, session, 0) : view.startDrag(null, shadow, session, 0);
    }

    @Override
    public boolean onDrag(View view, DragEvent event) {
        if (!(event.getLocalState() instanceof TermuxSession)) return false;
        ListView list = (ListView) view;
        if (event.getAction() == DragEvent.ACTION_DRAG_LOCATION) {
            int edge = list.getHeight() / 8;
            if (event.getY() < edge) list.smoothScrollBy(-edge, 150);
            else if (event.getY() > list.getHeight() - edge) list.smoothScrollBy(edge, 150);
        }
        if (event.getAction() != DragEvent.ACTION_DROP) return true;
        int position = list.pointToPosition((int) event.getX(), (int) event.getY());
        TermuxService service = mActivity.getTermuxService();
        if (service == null || !service.moveTermuxSession((TermuxSession) event.getLocalState(), position))
            return false;
        mActivity.termuxSessionListNotifyUpdated();
        list.clearChoices();
        int checked = service.getIndexOfSession(mActivity.getCurrentSession());
        if (checked >= 0) list.setItemChecked(checked, true);
        return true;
    }
}
