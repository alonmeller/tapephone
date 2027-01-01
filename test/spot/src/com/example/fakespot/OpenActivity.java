package com.example.fakespot;
import android.app.Activity; import android.graphics.Color; import android.os.Bundle; import android.util.Log; import android.widget.TextView;
/** Bright pink, so that a picture shows at once whether it could be seen. */
public class OpenActivity extends Activity { @Override protected void onCreate(Bundle b) { super.onCreate(b); Log.i("FakeSpot", "screen opened"); TextView t = new TextView(this); t.setBackgroundColor(Color.MAGENTA); t.setTextSize(34); t.setText("FAKE SPOT IS OPEN"); setContentView(t); } }
