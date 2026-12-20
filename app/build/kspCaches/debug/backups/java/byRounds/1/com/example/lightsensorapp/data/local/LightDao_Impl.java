package com.example.lightsensorapp.data.local;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import com.example.lightsensorapp.data.model.LightReading;
import com.example.lightsensorapp.data.model.ReadingStats;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Float;
import java.lang.Integer;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class LightDao_Impl implements LightDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<LightReading> __insertionAdapterOfLightReading;

  private final SharedSQLiteStatement __preparedStmtOfClearAll;

  public LightDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfLightReading = new EntityInsertionAdapter<LightReading>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `light_readings` (`id`,`timestamp`,`lux`,`proximity_covered`,`pitch_deg`,`azimuth_deg`,`motion_score`,`battery_temp_c`,`environment_label`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final LightReading entity) {
        statement.bindLong(1, entity.getId());
        statement.bindLong(2, entity.getTimestamp());
        statement.bindDouble(3, entity.getLux());
        final int _tmp = entity.getProximityCovered() ? 1 : 0;
        statement.bindLong(4, _tmp);
        if (entity.getPitchDeg() == null) {
          statement.bindNull(5);
        } else {
          statement.bindDouble(5, entity.getPitchDeg());
        }
        if (entity.getAzimuthDeg() == null) {
          statement.bindNull(6);
        } else {
          statement.bindDouble(6, entity.getAzimuthDeg());
        }
        if (entity.getMotionScore() == null) {
          statement.bindNull(7);
        } else {
          statement.bindDouble(7, entity.getMotionScore());
        }
        if (entity.getBatteryTempC() == null) {
          statement.bindNull(8);
        } else {
          statement.bindDouble(8, entity.getBatteryTempC());
        }
        statement.bindString(9, entity.getEnvironmentLabel());
      }
    };
    this.__preparedStmtOfClearAll = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM light_readings";
        return _query;
      }
    };
  }

  @Override
  public Object insertReading(final LightReading reading,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfLightReading.insertAndReturnId(reading);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAll(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAll.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearAll.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<LightReading>> getAllReadings() {
    final String _sql = "SELECT * FROM light_readings ORDER BY timestamp DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<List<LightReading>>() {
      @Override
      @NonNull
      public List<LightReading> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfLux = CursorUtil.getColumnIndexOrThrow(_cursor, "lux");
          final int _cursorIndexOfProximityCovered = CursorUtil.getColumnIndexOrThrow(_cursor, "proximity_covered");
          final int _cursorIndexOfPitchDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "pitch_deg");
          final int _cursorIndexOfAzimuthDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "azimuth_deg");
          final int _cursorIndexOfMotionScore = CursorUtil.getColumnIndexOrThrow(_cursor, "motion_score");
          final int _cursorIndexOfBatteryTempC = CursorUtil.getColumnIndexOrThrow(_cursor, "battery_temp_c");
          final int _cursorIndexOfEnvironmentLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "environment_label");
          final List<LightReading> _result = new ArrayList<LightReading>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final LightReading _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final float _tmpLux;
            _tmpLux = _cursor.getFloat(_cursorIndexOfLux);
            final boolean _tmpProximityCovered;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfProximityCovered);
            _tmpProximityCovered = _tmp != 0;
            final Float _tmpPitchDeg;
            if (_cursor.isNull(_cursorIndexOfPitchDeg)) {
              _tmpPitchDeg = null;
            } else {
              _tmpPitchDeg = _cursor.getFloat(_cursorIndexOfPitchDeg);
            }
            final Float _tmpAzimuthDeg;
            if (_cursor.isNull(_cursorIndexOfAzimuthDeg)) {
              _tmpAzimuthDeg = null;
            } else {
              _tmpAzimuthDeg = _cursor.getFloat(_cursorIndexOfAzimuthDeg);
            }
            final Float _tmpMotionScore;
            if (_cursor.isNull(_cursorIndexOfMotionScore)) {
              _tmpMotionScore = null;
            } else {
              _tmpMotionScore = _cursor.getFloat(_cursorIndexOfMotionScore);
            }
            final Float _tmpBatteryTempC;
            if (_cursor.isNull(_cursorIndexOfBatteryTempC)) {
              _tmpBatteryTempC = null;
            } else {
              _tmpBatteryTempC = _cursor.getFloat(_cursorIndexOfBatteryTempC);
            }
            final String _tmpEnvironmentLabel;
            _tmpEnvironmentLabel = _cursor.getString(_cursorIndexOfEnvironmentLabel);
            _item = new LightReading(_tmpId,_tmpTimestamp,_tmpLux,_tmpProximityCovered,_tmpPitchDeg,_tmpAzimuthDeg,_tmpMotionScore,_tmpBatteryTempC,_tmpEnvironmentLabel);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<LightReading>> getAllReadingsAscending() {
    final String _sql = "SELECT * FROM light_readings ORDER BY timestamp ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<List<LightReading>>() {
      @Override
      @NonNull
      public List<LightReading> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfLux = CursorUtil.getColumnIndexOrThrow(_cursor, "lux");
          final int _cursorIndexOfProximityCovered = CursorUtil.getColumnIndexOrThrow(_cursor, "proximity_covered");
          final int _cursorIndexOfPitchDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "pitch_deg");
          final int _cursorIndexOfAzimuthDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "azimuth_deg");
          final int _cursorIndexOfMotionScore = CursorUtil.getColumnIndexOrThrow(_cursor, "motion_score");
          final int _cursorIndexOfBatteryTempC = CursorUtil.getColumnIndexOrThrow(_cursor, "battery_temp_c");
          final int _cursorIndexOfEnvironmentLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "environment_label");
          final List<LightReading> _result = new ArrayList<LightReading>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final LightReading _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final float _tmpLux;
            _tmpLux = _cursor.getFloat(_cursorIndexOfLux);
            final boolean _tmpProximityCovered;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfProximityCovered);
            _tmpProximityCovered = _tmp != 0;
            final Float _tmpPitchDeg;
            if (_cursor.isNull(_cursorIndexOfPitchDeg)) {
              _tmpPitchDeg = null;
            } else {
              _tmpPitchDeg = _cursor.getFloat(_cursorIndexOfPitchDeg);
            }
            final Float _tmpAzimuthDeg;
            if (_cursor.isNull(_cursorIndexOfAzimuthDeg)) {
              _tmpAzimuthDeg = null;
            } else {
              _tmpAzimuthDeg = _cursor.getFloat(_cursorIndexOfAzimuthDeg);
            }
            final Float _tmpMotionScore;
            if (_cursor.isNull(_cursorIndexOfMotionScore)) {
              _tmpMotionScore = null;
            } else {
              _tmpMotionScore = _cursor.getFloat(_cursorIndexOfMotionScore);
            }
            final Float _tmpBatteryTempC;
            if (_cursor.isNull(_cursorIndexOfBatteryTempC)) {
              _tmpBatteryTempC = null;
            } else {
              _tmpBatteryTempC = _cursor.getFloat(_cursorIndexOfBatteryTempC);
            }
            final String _tmpEnvironmentLabel;
            _tmpEnvironmentLabel = _cursor.getString(_cursorIndexOfEnvironmentLabel);
            _item = new LightReading(_tmpId,_tmpTimestamp,_tmpLux,_tmpProximityCovered,_tmpPitchDeg,_tmpAzimuthDeg,_tmpMotionScore,_tmpBatteryTempC,_tmpEnvironmentLabel);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getAllReadingsSnapshot(final Continuation<? super List<LightReading>> $completion) {
    final String _sql = "SELECT * FROM light_readings ORDER BY timestamp ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<LightReading>>() {
      @Override
      @NonNull
      public List<LightReading> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfLux = CursorUtil.getColumnIndexOrThrow(_cursor, "lux");
          final int _cursorIndexOfProximityCovered = CursorUtil.getColumnIndexOrThrow(_cursor, "proximity_covered");
          final int _cursorIndexOfPitchDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "pitch_deg");
          final int _cursorIndexOfAzimuthDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "azimuth_deg");
          final int _cursorIndexOfMotionScore = CursorUtil.getColumnIndexOrThrow(_cursor, "motion_score");
          final int _cursorIndexOfBatteryTempC = CursorUtil.getColumnIndexOrThrow(_cursor, "battery_temp_c");
          final int _cursorIndexOfEnvironmentLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "environment_label");
          final List<LightReading> _result = new ArrayList<LightReading>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final LightReading _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final float _tmpLux;
            _tmpLux = _cursor.getFloat(_cursorIndexOfLux);
            final boolean _tmpProximityCovered;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfProximityCovered);
            _tmpProximityCovered = _tmp != 0;
            final Float _tmpPitchDeg;
            if (_cursor.isNull(_cursorIndexOfPitchDeg)) {
              _tmpPitchDeg = null;
            } else {
              _tmpPitchDeg = _cursor.getFloat(_cursorIndexOfPitchDeg);
            }
            final Float _tmpAzimuthDeg;
            if (_cursor.isNull(_cursorIndexOfAzimuthDeg)) {
              _tmpAzimuthDeg = null;
            } else {
              _tmpAzimuthDeg = _cursor.getFloat(_cursorIndexOfAzimuthDeg);
            }
            final Float _tmpMotionScore;
            if (_cursor.isNull(_cursorIndexOfMotionScore)) {
              _tmpMotionScore = null;
            } else {
              _tmpMotionScore = _cursor.getFloat(_cursorIndexOfMotionScore);
            }
            final Float _tmpBatteryTempC;
            if (_cursor.isNull(_cursorIndexOfBatteryTempC)) {
              _tmpBatteryTempC = null;
            } else {
              _tmpBatteryTempC = _cursor.getFloat(_cursorIndexOfBatteryTempC);
            }
            final String _tmpEnvironmentLabel;
            _tmpEnvironmentLabel = _cursor.getString(_cursorIndexOfEnvironmentLabel);
            _item = new LightReading(_tmpId,_tmpTimestamp,_tmpLux,_tmpProximityCovered,_tmpPitchDeg,_tmpAzimuthDeg,_tmpMotionScore,_tmpBatteryTempC,_tmpEnvironmentLabel);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<LightReading>> getRecentReadings(final int limit) {
    final String _sql = "SELECT * FROM light_readings ORDER BY timestamp DESC LIMIT ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, limit);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<List<LightReading>>() {
      @Override
      @NonNull
      public List<LightReading> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfLux = CursorUtil.getColumnIndexOrThrow(_cursor, "lux");
          final int _cursorIndexOfProximityCovered = CursorUtil.getColumnIndexOrThrow(_cursor, "proximity_covered");
          final int _cursorIndexOfPitchDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "pitch_deg");
          final int _cursorIndexOfAzimuthDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "azimuth_deg");
          final int _cursorIndexOfMotionScore = CursorUtil.getColumnIndexOrThrow(_cursor, "motion_score");
          final int _cursorIndexOfBatteryTempC = CursorUtil.getColumnIndexOrThrow(_cursor, "battery_temp_c");
          final int _cursorIndexOfEnvironmentLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "environment_label");
          final List<LightReading> _result = new ArrayList<LightReading>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final LightReading _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final float _tmpLux;
            _tmpLux = _cursor.getFloat(_cursorIndexOfLux);
            final boolean _tmpProximityCovered;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfProximityCovered);
            _tmpProximityCovered = _tmp != 0;
            final Float _tmpPitchDeg;
            if (_cursor.isNull(_cursorIndexOfPitchDeg)) {
              _tmpPitchDeg = null;
            } else {
              _tmpPitchDeg = _cursor.getFloat(_cursorIndexOfPitchDeg);
            }
            final Float _tmpAzimuthDeg;
            if (_cursor.isNull(_cursorIndexOfAzimuthDeg)) {
              _tmpAzimuthDeg = null;
            } else {
              _tmpAzimuthDeg = _cursor.getFloat(_cursorIndexOfAzimuthDeg);
            }
            final Float _tmpMotionScore;
            if (_cursor.isNull(_cursorIndexOfMotionScore)) {
              _tmpMotionScore = null;
            } else {
              _tmpMotionScore = _cursor.getFloat(_cursorIndexOfMotionScore);
            }
            final Float _tmpBatteryTempC;
            if (_cursor.isNull(_cursorIndexOfBatteryTempC)) {
              _tmpBatteryTempC = null;
            } else {
              _tmpBatteryTempC = _cursor.getFloat(_cursorIndexOfBatteryTempC);
            }
            final String _tmpEnvironmentLabel;
            _tmpEnvironmentLabel = _cursor.getString(_cursorIndexOfEnvironmentLabel);
            _item = new LightReading(_tmpId,_tmpTimestamp,_tmpLux,_tmpProximityCovered,_tmpPitchDeg,_tmpAzimuthDeg,_tmpMotionScore,_tmpBatteryTempC,_tmpEnvironmentLabel);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<LightReading>> getReadingsSince(final long sinceTimestamp) {
    final String _sql = "SELECT * FROM light_readings WHERE timestamp >= ? ORDER BY timestamp ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, sinceTimestamp);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<List<LightReading>>() {
      @Override
      @NonNull
      public List<LightReading> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfLux = CursorUtil.getColumnIndexOrThrow(_cursor, "lux");
          final int _cursorIndexOfProximityCovered = CursorUtil.getColumnIndexOrThrow(_cursor, "proximity_covered");
          final int _cursorIndexOfPitchDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "pitch_deg");
          final int _cursorIndexOfAzimuthDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "azimuth_deg");
          final int _cursorIndexOfMotionScore = CursorUtil.getColumnIndexOrThrow(_cursor, "motion_score");
          final int _cursorIndexOfBatteryTempC = CursorUtil.getColumnIndexOrThrow(_cursor, "battery_temp_c");
          final int _cursorIndexOfEnvironmentLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "environment_label");
          final List<LightReading> _result = new ArrayList<LightReading>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final LightReading _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final float _tmpLux;
            _tmpLux = _cursor.getFloat(_cursorIndexOfLux);
            final boolean _tmpProximityCovered;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfProximityCovered);
            _tmpProximityCovered = _tmp != 0;
            final Float _tmpPitchDeg;
            if (_cursor.isNull(_cursorIndexOfPitchDeg)) {
              _tmpPitchDeg = null;
            } else {
              _tmpPitchDeg = _cursor.getFloat(_cursorIndexOfPitchDeg);
            }
            final Float _tmpAzimuthDeg;
            if (_cursor.isNull(_cursorIndexOfAzimuthDeg)) {
              _tmpAzimuthDeg = null;
            } else {
              _tmpAzimuthDeg = _cursor.getFloat(_cursorIndexOfAzimuthDeg);
            }
            final Float _tmpMotionScore;
            if (_cursor.isNull(_cursorIndexOfMotionScore)) {
              _tmpMotionScore = null;
            } else {
              _tmpMotionScore = _cursor.getFloat(_cursorIndexOfMotionScore);
            }
            final Float _tmpBatteryTempC;
            if (_cursor.isNull(_cursorIndexOfBatteryTempC)) {
              _tmpBatteryTempC = null;
            } else {
              _tmpBatteryTempC = _cursor.getFloat(_cursorIndexOfBatteryTempC);
            }
            final String _tmpEnvironmentLabel;
            _tmpEnvironmentLabel = _cursor.getString(_cursorIndexOfEnvironmentLabel);
            _item = new LightReading(_tmpId,_tmpTimestamp,_tmpLux,_tmpProximityCovered,_tmpPitchDeg,_tmpAzimuthDeg,_tmpMotionScore,_tmpBatteryTempC,_tmpEnvironmentLabel);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Long> getLatestTimestamp() {
    final String _sql = "SELECT MAX(timestamp) FROM light_readings";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<Long>() {
      @Override
      @Nullable
      public Long call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Long _result;
          if (_cursor.moveToFirst()) {
            final Long _tmp;
            if (_cursor.isNull(0)) {
              _tmp = null;
            } else {
              _tmp = _cursor.getLong(0);
            }
            _result = _tmp;
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Integer> getReadingCount() {
    final String _sql = "SELECT COUNT(*) FROM light_readings";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Integer> getCoveredReadingCount() {
    final String _sql = "SELECT COUNT(*) FROM light_readings WHERE proximity_covered = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<ReadingStats> getOverallStats() {
    final String _sql = "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<ReadingStats>() {
      @Override
      @NonNull
      public ReadingStats call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfCount = 0;
          final int _cursorIndexOfMinLux = 1;
          final int _cursorIndexOfMaxLux = 2;
          final int _cursorIndexOfAvgLux = 3;
          final ReadingStats _result;
          if (_cursor.moveToFirst()) {
            final int _tmpCount;
            _tmpCount = _cursor.getInt(_cursorIndexOfCount);
            final Float _tmpMinLux;
            if (_cursor.isNull(_cursorIndexOfMinLux)) {
              _tmpMinLux = null;
            } else {
              _tmpMinLux = _cursor.getFloat(_cursorIndexOfMinLux);
            }
            final Float _tmpMaxLux;
            if (_cursor.isNull(_cursorIndexOfMaxLux)) {
              _tmpMaxLux = null;
            } else {
              _tmpMaxLux = _cursor.getFloat(_cursorIndexOfMaxLux);
            }
            final Float _tmpAvgLux;
            if (_cursor.isNull(_cursorIndexOfAvgLux)) {
              _tmpAvgLux = null;
            } else {
              _tmpAvgLux = _cursor.getFloat(_cursorIndexOfAvgLux);
            }
            _result = new ReadingStats(_tmpCount,_tmpMinLux,_tmpMaxLux,_tmpAvgLux);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<ReadingStats> getOverallStatsExcludingCovered() {
    final String _sql = "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings WHERE proximity_covered = 0";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<ReadingStats>() {
      @Override
      @NonNull
      public ReadingStats call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfCount = 0;
          final int _cursorIndexOfMinLux = 1;
          final int _cursorIndexOfMaxLux = 2;
          final int _cursorIndexOfAvgLux = 3;
          final ReadingStats _result;
          if (_cursor.moveToFirst()) {
            final int _tmpCount;
            _tmpCount = _cursor.getInt(_cursorIndexOfCount);
            final Float _tmpMinLux;
            if (_cursor.isNull(_cursorIndexOfMinLux)) {
              _tmpMinLux = null;
            } else {
              _tmpMinLux = _cursor.getFloat(_cursorIndexOfMinLux);
            }
            final Float _tmpMaxLux;
            if (_cursor.isNull(_cursorIndexOfMaxLux)) {
              _tmpMaxLux = null;
            } else {
              _tmpMaxLux = _cursor.getFloat(_cursorIndexOfMaxLux);
            }
            final Float _tmpAvgLux;
            if (_cursor.isNull(_cursorIndexOfAvgLux)) {
              _tmpAvgLux = null;
            } else {
              _tmpAvgLux = _cursor.getFloat(_cursorIndexOfAvgLux);
            }
            _result = new ReadingStats(_tmpCount,_tmpMinLux,_tmpMaxLux,_tmpAvgLux);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<ReadingStats> getStatsSince(final long sinceTimestamp) {
    final String _sql = "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings WHERE timestamp >= ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, sinceTimestamp);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<ReadingStats>() {
      @Override
      @NonNull
      public ReadingStats call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfCount = 0;
          final int _cursorIndexOfMinLux = 1;
          final int _cursorIndexOfMaxLux = 2;
          final int _cursorIndexOfAvgLux = 3;
          final ReadingStats _result;
          if (_cursor.moveToFirst()) {
            final int _tmpCount;
            _tmpCount = _cursor.getInt(_cursorIndexOfCount);
            final Float _tmpMinLux;
            if (_cursor.isNull(_cursorIndexOfMinLux)) {
              _tmpMinLux = null;
            } else {
              _tmpMinLux = _cursor.getFloat(_cursorIndexOfMinLux);
            }
            final Float _tmpMaxLux;
            if (_cursor.isNull(_cursorIndexOfMaxLux)) {
              _tmpMaxLux = null;
            } else {
              _tmpMaxLux = _cursor.getFloat(_cursorIndexOfMaxLux);
            }
            final Float _tmpAvgLux;
            if (_cursor.isNull(_cursorIndexOfAvgLux)) {
              _tmpAvgLux = null;
            } else {
              _tmpAvgLux = _cursor.getFloat(_cursorIndexOfAvgLux);
            }
            _result = new ReadingStats(_tmpCount,_tmpMinLux,_tmpMaxLux,_tmpAvgLux);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<ReadingStats> getStatsSinceExcludingCovered(final long sinceTimestamp) {
    final String _sql = "SELECT COUNT(*) AS count, MIN(lux) AS minLux, MAX(lux) AS maxLux, AVG(lux) AS avgLux FROM light_readings WHERE timestamp >= ? AND proximity_covered = 0";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, sinceTimestamp);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<ReadingStats>() {
      @Override
      @NonNull
      public ReadingStats call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfCount = 0;
          final int _cursorIndexOfMinLux = 1;
          final int _cursorIndexOfMaxLux = 2;
          final int _cursorIndexOfAvgLux = 3;
          final ReadingStats _result;
          if (_cursor.moveToFirst()) {
            final int _tmpCount;
            _tmpCount = _cursor.getInt(_cursorIndexOfCount);
            final Float _tmpMinLux;
            if (_cursor.isNull(_cursorIndexOfMinLux)) {
              _tmpMinLux = null;
            } else {
              _tmpMinLux = _cursor.getFloat(_cursorIndexOfMinLux);
            }
            final Float _tmpMaxLux;
            if (_cursor.isNull(_cursorIndexOfMaxLux)) {
              _tmpMaxLux = null;
            } else {
              _tmpMaxLux = _cursor.getFloat(_cursorIndexOfMaxLux);
            }
            final Float _tmpAvgLux;
            if (_cursor.isNull(_cursorIndexOfAvgLux)) {
              _tmpAvgLux = null;
            } else {
              _tmpAvgLux = _cursor.getFloat(_cursorIndexOfAvgLux);
            }
            _result = new ReadingStats(_tmpCount,_tmpMinLux,_tmpMaxLux,_tmpAvgLux);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<LightReading> getPeakDirectionalReading() {
    final String _sql = "SELECT * FROM light_readings WHERE proximity_covered = 0 AND (pitch_deg IS NOT NULL OR azimuth_deg IS NOT NULL) ORDER BY lux DESC LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"light_readings"}, new Callable<LightReading>() {
      @Override
      @Nullable
      public LightReading call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfLux = CursorUtil.getColumnIndexOrThrow(_cursor, "lux");
          final int _cursorIndexOfProximityCovered = CursorUtil.getColumnIndexOrThrow(_cursor, "proximity_covered");
          final int _cursorIndexOfPitchDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "pitch_deg");
          final int _cursorIndexOfAzimuthDeg = CursorUtil.getColumnIndexOrThrow(_cursor, "azimuth_deg");
          final int _cursorIndexOfMotionScore = CursorUtil.getColumnIndexOrThrow(_cursor, "motion_score");
          final int _cursorIndexOfBatteryTempC = CursorUtil.getColumnIndexOrThrow(_cursor, "battery_temp_c");
          final int _cursorIndexOfEnvironmentLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "environment_label");
          final LightReading _result;
          if (_cursor.moveToFirst()) {
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final float _tmpLux;
            _tmpLux = _cursor.getFloat(_cursorIndexOfLux);
            final boolean _tmpProximityCovered;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfProximityCovered);
            _tmpProximityCovered = _tmp != 0;
            final Float _tmpPitchDeg;
            if (_cursor.isNull(_cursorIndexOfPitchDeg)) {
              _tmpPitchDeg = null;
            } else {
              _tmpPitchDeg = _cursor.getFloat(_cursorIndexOfPitchDeg);
            }
            final Float _tmpAzimuthDeg;
            if (_cursor.isNull(_cursorIndexOfAzimuthDeg)) {
              _tmpAzimuthDeg = null;
            } else {
              _tmpAzimuthDeg = _cursor.getFloat(_cursorIndexOfAzimuthDeg);
            }
            final Float _tmpMotionScore;
            if (_cursor.isNull(_cursorIndexOfMotionScore)) {
              _tmpMotionScore = null;
            } else {
              _tmpMotionScore = _cursor.getFloat(_cursorIndexOfMotionScore);
            }
            final Float _tmpBatteryTempC;
            if (_cursor.isNull(_cursorIndexOfBatteryTempC)) {
              _tmpBatteryTempC = null;
            } else {
              _tmpBatteryTempC = _cursor.getFloat(_cursorIndexOfBatteryTempC);
            }
            final String _tmpEnvironmentLabel;
            _tmpEnvironmentLabel = _cursor.getString(_cursorIndexOfEnvironmentLabel);
            _result = new LightReading(_tmpId,_tmpTimestamp,_tmpLux,_tmpProximityCovered,_tmpPitchDeg,_tmpAzimuthDeg,_tmpMotionScore,_tmpBatteryTempC,_tmpEnvironmentLabel);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
