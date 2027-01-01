package com.example.fakeplayer;
import android.app.Activity; import android.content.Intent; import android.os.Bundle;
public class FakeActivity extends Activity { @Override protected void onCreate(Bundle b) { super.onCreate(b); Intent i = new Intent(this, PlayerService.class).setAction("start"); if (getIntent().getExtras() != null) i.putExtras(getIntent().getExtras()); startForegroundService(i); finish(); } }
