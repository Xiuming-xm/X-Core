package com.xiuming.xcore.log;

public interface LogSink
{

    boolean open(String ownerId, String header);

    void write(String ownerId, LogLevel level, String feature, String step, String text);

    void flush(String ownerId);

    LogSink NONE = new LogSink()
    {
        @Override
        public boolean open(String ownerId, String header)
        {
            return false;
        }

        @Override
        public void write(String ownerId, LogLevel level, String feature, String step, String text)
        {
        }

        @Override
        public void flush(String ownerId)
        {
        }
    };
}
