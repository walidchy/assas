package ma.assas.app.fake;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;

/**
 * A stand-in for a game or a video app. It is written in Java because it runs in the test
 * package's own process, where the Kotlin runtime of the app is not available.
 */
public class FakeGameActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView view = new TextView(this);
        view.setText("FAKE GAME");
        view.setTextSize(40);
        view.setTextColor(Color.WHITE);
        view.setBackgroundColor(Color.rgb(20, 60, 160));
        view.setGravity(Gravity.CENTER);
        setContentView(view);
        if (getIntent().getBooleanExtra("asks", false)) {
            new AlertDialog.Builder(this).setMessage("RATE THIS GAME").setPositiveButton("LATER", null).show();
        }
    }

    /** What video apps do: shrink into a floating window instead of stopping. */
    @Override
    protected void onUserLeaveHint() {
        if (getIntent().getBooleanExtra("pip", false)) {
            enterPictureInPictureMode(new PictureInPictureParams.Builder().build());
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, Configuration config) {
        super.onPictureInPictureModeChanged(inPip, config);
        if (inPip) Log.i("FakeGame", "entered-pip");
    }
}
