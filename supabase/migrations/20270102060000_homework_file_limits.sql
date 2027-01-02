begin;

alter table public.homework_attempt_files
    drop constraint homework_attempt_files_content_check,
    add constraint homework_attempt_files_content_check
        check (octet_length(content) between 1 and 16777216);

create or replace function private.homework_file_manifest(files jsonb, source jsonb) returns jsonb
language plpgsql immutable set search_path = '' as $$
declare
    manifest jsonb := '[]';
    item jsonb;
    entry jsonb;
    id uuid;
    ids uuid[] := '{}';
    file_size integer;
    total integer := 0;
begin
    if jsonb_typeof(files) is distinct from 'array' then
        raise exception 'homework_invalid_files' using errcode = '22023';
    end if;
    if jsonb_array_length(files) > 5 then
        raise exception 'homework_invalid_files' using errcode = '22023';
    end if;
    for item in select value from jsonb_array_elements(files) loop
        if jsonb_typeof(item->'id') is distinct from 'string' then
            raise exception 'homework_invalid_files' using errcode = '22023';
        end if;
        id := (item->>'id')::uuid;
        if id = any(ids) then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
        ids := array_append(ids, id);
        if item ? 'content' then
            if jsonb_typeof(item->'name') is distinct from 'string'
               or char_length(btrim(item->>'name')) not between 1 and 200
               or item->>'name' ~ '[[:cntrl:]/\\]'
               or jsonb_typeof(item->'size') is distinct from 'number'
               or jsonb_typeof(item->'content') is distinct from 'string'
               or length(item->>'content') > 22369624 then
                raise exception 'homework_invalid_files' using errcode = '22023';
            end if;
            file_size := (item->>'size')::integer;
            entry := jsonb_build_object('id', id, 'name', item->>'name', 'size', file_size);
        else
            select value into entry from jsonb_array_elements(source) where value->>'id' = id::text;
            if not found then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
            file_size := (entry->>'size')::integer;
        end if;
        if file_size not between 1 and 16777216 then
            raise exception 'homework_invalid_files' using errcode = '22023';
        end if;
        total := total + file_size;
        manifest := manifest || jsonb_build_array(entry);
    end loop;
    if total > 25165824 then raise exception 'homework_invalid_files' using errcode = '22023'; end if;
    return manifest;
end;
$$;

commit;
