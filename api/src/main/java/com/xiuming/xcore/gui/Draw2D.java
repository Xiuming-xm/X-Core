package com.xiuming.xcore.gui;

public interface Draw2D
{

    void rect(float x, float y, float width, float height, int argb);

    void roundedRect(float x, float y, float width, float height, float radius, int argb);

    void roundedOutline(float x, float y, float width, float height, float radius, float lineWidth, int argb);

    void line(float x1, float y1, float x2, float y2, float width, int argb);

    void circle(float centerX, float centerY, float radius, int argb);

    void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int argb);

    void gradientRect(float x, float y, float width, float height, int topArgb, int bottomArgb);

    void beginClip(float x, float y, float width, float height);

    void endClip();

    void pushTransform();

    void translate(float x, float y);

    void scale(float factor);

    void popTransform();

    boolean available();

    Draw2D NONE = new Draw2D()
    {
        @Override
        public void rect(float x, float y, float width, float height, int argb)
        {
        }

        @Override
        public void roundedRect(float x, float y, float width, float height, float radius, int argb)
        {
        }

        @Override
        public void roundedOutline(float x, float y, float width, float height, float radius, float lineWidth, int argb)
        {
        }

        @Override
        public void line(float x1, float y1, float x2, float y2, float width, int argb)
        {
        }

        @Override
        public void circle(float centerX, float centerY, float radius, int argb)
        {
        }

        @Override
        public void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int argb)
        {
        }

        @Override
        public void gradientRect(float x, float y, float width, float height, int topArgb, int bottomArgb)
        {
        }

        @Override
        public void beginClip(float x, float y, float width, float height)
        {
        }

        @Override
        public void endClip()
        {
        }

        @Override
        public void pushTransform()
        {
        }

        @Override
        public void translate(float x, float y)
        {
        }

        @Override
        public void scale(float factor)
        {
        }

        @Override
        public void popTransform()
        {
        }

        @Override
        public boolean available()
        {
            return false;
        }
    };
}
