package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ListValue
{

    public static final String DEFAULT_PROFILE = "默认";

    public enum Mode
    {
        BLACKLIST("黑名单"),
        WHITELIST("白名单");

        private final String label;

        private Mode(String label)
        {
            this.label = label;
        }

        public String label()
        {
            return this.label;
        }

        public String labelKey()
        {
            return "xcore.list.mode." + this.name().toLowerCase(Locale.ROOT);
        }

        public Mode next()
        {
            return this == BLACKLIST ? WHITELIST : BLACKLIST;
        }
    }

    public static final class Profile
    {
        private final Mode mode;
        private final List<String> entries;

        private Profile(Mode mode, List<String> entries)
        {
            this.mode = mode == null ? Mode.BLACKLIST : mode;
            this.entries = Collections.unmodifiableList(new ArrayList<String>(
                    entries == null ? Collections.<String>emptyList() : entries));
        }

        public Mode mode()
        {
            return this.mode;
        }

        public List<String> entries()
        {
            return this.entries;
        }

        @Override
        public boolean equals(Object other)
        {
            if (this == other)
            {
                return true;
            }

            if (!(other instanceof Profile))
            {
                return false;
            }

            final Profile that = (Profile) other;
            return this.mode == that.mode && this.entries.equals(that.entries);
        }

        @Override
        public int hashCode()
        {
            return 31 * this.mode.hashCode() + this.entries.hashCode();
        }

        @Override
        public String toString()
        {
            return this.mode + ":" + this.entries;
        }
    }

    private final Map<String, Profile> profiles;
    private final String activeProfile;

    private ListValue(Map<String, Profile> profiles, String activeProfile)
    {
        final LinkedHashMap<String, Profile> copy = new LinkedHashMap<String, Profile>();

        if (profiles != null)
        {
            for (final Map.Entry<String, Profile> entry : profiles.entrySet())
            {
                final String name = cleanName(entry.getKey());

                if (entry.getValue() != null)
                {
                    copy.put(name, entry.getValue());
                }
            }
        }

        if (copy.isEmpty())
        {
            copy.put(DEFAULT_PROFILE, new Profile(Mode.BLACKLIST, Collections.<String>emptyList()));
        }

        String active = cleanName(activeProfile);

        if (!copy.containsKey(active))
        {
            active = copy.keySet().iterator().next();
        }

        this.profiles = Collections.unmodifiableMap(copy);
        this.activeProfile = active;
    }

    public static ListValue empty()
    {
        return new ListValue(Mode.BLACKLIST, Collections.<String>emptyList());
    }

    public static ListValue of(Mode mode, List<String> entries)
    {
        return new ListValue(mode, entries);
    }

    private ListValue(Mode mode, List<String> entries)
    {
        this.profiles = Collections.singletonMap(DEFAULT_PROFILE,
                new Profile(mode, entries == null ? Collections.<String>emptyList() : entries));
        this.activeProfile = DEFAULT_PROFILE;
    }

    public static Profile profileOf(Mode mode, List<String> entries)
    {
        return new Profile(mode, entries);
    }

    public static ListValue ofProfiles(Map<String, Profile> profiles, String activeProfile)
    {
        if (profiles == null || profiles.isEmpty())
        {
            return empty();
        }

        return new ListValue(profiles, activeProfile);
    }

    private static String cleanName(String name)
    {
        final String trimmed = name == null ? "" : name.trim();
        return trimmed.isEmpty() ? DEFAULT_PROFILE : trimmed;
    }

    public ListValue withMode(Mode next)
    {
        return this.withProfile(this.activeProfile, next, this.entries());
    }

    public ListValue withEntries(List<String> next)
    {
        return this.withProfile(this.activeProfile, this.mode(), next);
    }

    public Mode mode()
    {
        return this.profiles.get(this.activeProfile).mode();
    }

    public List<String> entries()
    {
        return this.profiles.get(this.activeProfile).entries();
    }

    public boolean contains(String id)
    {
        return this.entries().contains(id);
    }

    public boolean isEmpty()
    {
        return this.entries().isEmpty();
    }

    public String activeProfile()
    {
        return this.activeProfile;
    }

    public List<String> profileNames()
    {
        return Collections.unmodifiableList(new ArrayList<String>(this.profiles.keySet()));
    }

    public Profile profile(String name)
    {
        return this.profiles.get(cleanName(name));
    }

    public boolean hasProfile(String name)
    {
        return this.profiles.containsKey(cleanName(name));
    }

    public ListValue withProfile(String name, Mode mode, List<String> entries)
    {
        final String clean = cleanName(name);
        final boolean existed = this.profiles.containsKey(clean);
        final LinkedHashMap<String, Profile> next = new LinkedHashMap<String, Profile>(this.profiles);
        next.put(clean, new Profile(mode, entries));
        return new ListValue(next, existed ? this.activeProfile : clean);
    }

    public ListValue withActiveProfile(String name)
    {
        final String clean = cleanName(name);
        return this.profiles.containsKey(clean) && !this.activeProfile.equals(clean)
                ? new ListValue(this.profiles, clean) : this;
    }

    public ListValue withoutProfile(String name)
    {
        final String clean = cleanName(name);

        if (!this.profiles.containsKey(clean) || this.profiles.size() <= 1)
        {
            return this;
        }

        final List<String> order = this.profileNames();
        final int index = order.indexOf(clean);
        String active = this.activeProfile;

        if (active.equals(clean))
        {
            active = index > 0 ? order.get(index - 1) : order.get((index + 1) % order.size());
        }

        final LinkedHashMap<String, Profile> next = new LinkedHashMap<String, Profile>(this.profiles);
        next.remove(clean);
        return new ListValue(next, active);
    }

    public ListValue renameProfile(String oldName, String newName)
    {
        final String from = cleanName(oldName);
        final String to = cleanName(newName);

        if (!this.profiles.containsKey(from) || from.equals(to) || this.profiles.containsKey(to))
        {
            return this;
        }

        final LinkedHashMap<String, Profile> next = new LinkedHashMap<String, Profile>();

        for (final Map.Entry<String, Profile> entry : this.profiles.entrySet())
        {
            next.put(from.equals(entry.getKey()) ? to : entry.getKey(), entry.getValue());
        }

        return new ListValue(next, this.activeProfile.equals(from) ? to : this.activeProfile);
    }

    @Override
    public boolean equals(Object other)
    {
        if (this == other)
        {
            return true;
        }

        if (!(other instanceof ListValue))
        {
            return false;
        }

        final ListValue that = (ListValue) other;
        return this.activeProfile.equals(that.activeProfile) && this.profiles.equals(that.profiles);
    }

    @Override
    public int hashCode()
    {
        return 31 * this.profiles.hashCode() + this.activeProfile.hashCode();
    }

    @Override
    public String toString()
    {
        return this.activeProfile + "=" + this.mode() + ":" + this.entries() + ",profiles=" + this.profiles.keySet();
    }
}
