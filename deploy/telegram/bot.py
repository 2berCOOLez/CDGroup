"""CDGroup notification-only Telegram worker. Secrets are read from mounted files."""
from __future__ import annotations

import json
import logging
import os
from pathlib import Path
import random
import re
import signal
import ssl
import uuid
import threading
import time
from urllib.error import HTTPError, URLError
from urllib.parse import urlsplit
from urllib.request import Request, build_opener, HTTPRedirectHandler, HTTPSHandler, ProxyHandler

HEARTBEAT = Path('/tmp/cdgroup-telegram-heartbeat')
LOG = logging.getLogger('cdgroup.telegram')
STOP = threading.Event()
class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *_args, **_kwargs):
        return None


def https_opener():
    return build_opener(ProxyHandler({}), NoRedirect(), HTTPSHandler(context=ssl.create_default_context()))


TOKEN_PATTERN = re.compile(r'^[a-f0-9]{64}$')


class TelegramError(Exception):
    def __init__(self, code: int, retry_after: int = 0):
        self.code = code
        self.retry_after = retry_after
        super().__init__('Telegram request failed')


class Telegram:
    def __init__(self, token: str):
        if not re.fullmatch(r'\d+:[A-Za-z0-9_-]+', token):
            raise ValueError('Invalid bot token format')
        self._base = 'https://api.telegram.org/bot' + token + '/'
        self._opener = https_opener()
        self._lock = threading.Lock()
        self._next_global = 0.0
        self._next_chat: dict[int, float] = {}
        self._blocked_until = 0.0

    def call(self, method: str, payload: dict):
        request = Request(self._base + method, data=json.dumps(payload).encode(),
                          headers={'Content-Type': 'application/json'}, method='POST')
        try:
            with self._opener.open(request, timeout=35) as response:
                data = json.load(response)
        except HTTPError as error:
            try:
                data = json.loads(error.read(65536))
            except (ValueError, OSError):
                data = {'error_code': error.code}
            finally:
                error.close()
            raise TelegramError(int(data.get('error_code', error.code)),
                                int(data.get('parameters', {}).get('retry_after', 0))) from None
        except (URLError, TimeoutError, OSError, ValueError):
            # Never log urllib's exception: it contains the URL, hence the bot token.
            raise TelegramError(0) from None
        if not data.get('ok'):
            raise TelegramError(int(data.get('error_code', 0)),
                                int(data.get('parameters', {}).get('retry_after', 0)))
        return data['result']

    def send(self, chat: int, text: str):
        if STOP.is_set():
            return False
        # No parse_mode, links, keyboards, menus, or attachments.
        with self._lock:
            now = time.monotonic()
            wait = max(self._next_global, self._next_chat.get(chat, 0), self._blocked_until) - now
            if wait > 0 and STOP.wait(wait):
                return False
            now = time.monotonic()
            self._next_global = now + 0.12
            self._next_chat[chat] = now + 1.1
            if len(self._next_chat) > 10000:
                self._next_chat = {k: v for k, v in self._next_chat.items() if v > now}
        self.call('sendMessage', {'chat_id': chat, 'text': text,
                                  'link_preview_options': {'is_disabled': True}})
        return True

    def rate_limit(self, seconds: int):
        with self._lock:
            self._blocked_until = max(self._blocked_until, time.monotonic() + max(seconds, 1))


def retry_policy(error: TelegramError, attempt: int) -> tuple[str, int]:
    if error.code == 429:
        return 'rate_limit', max(1, error.retry_after)
    if error.code == 403:
        return 'blocked', 0
    if error.code == 401:
        raise RuntimeError('Bot authorization failed')
    if error.code and error.code < 500:
        return 'failed', 0
    return 'retry', min(600, 5 * 2 ** min(attempt, 7)) + random.randint(0, 5)


def split_message(text: str, limit: int = 3500) -> list[str]:
    # Conservative limit also fits Telegram's UTF-16 message length for our templates.
    result, part = [], ''
    for line in text.splitlines():
        for offset in range(0, max(len(line), 1), 1500):
            piece = line[offset:offset + 1500]
            candidate = part + ('\n' if part else '') + piece
            if len(candidate.encode('utf-16-le')) // 2 > limit:
                if part:
                    result.append(part)
                part = piece
            else:
                part = candidate
    if part:
        result.append(part)
    return result



class BackendError(Exception):
    def __init__(self, status: int):
        self.status = status
        super().__init__('CDGroup API request failed')

    @property
    def fatal(self):
        return self.status in (401, 403, 404)


class Backend:
    ENDPOINTS = frozenset(('health', 'lease', 'offset', 'candidate', 'tick', 'claim', 'finish'))

    def __init__(self, origin: str, public_key: str, worker_key: str, opener=None):
        parsed = urlsplit(origin)
        if (parsed.scheme != 'https' or not parsed.hostname or parsed.username or parsed.password
                or parsed.query or parsed.fragment or parsed.path not in ('', '/')):
            raise ValueError('CDGROUP_API_URL must be an HTTPS origin')
        if not public_key or not worker_key:
            raise ValueError('CDGroup API credentials missing')
        self.origin = origin.rstrip('/')
        self._public_key = public_key
        self._worker_key = worker_key
        self._opener = opener or https_opener()
        self.worker = str(uuid.uuid4())
        self._claim_request = None
        self._claim_lock = threading.Lock()

    def rpc(self, name: str, payload=None):
        if name not in self.ENDPOINTS:
            raise ValueError('Unsupported worker operation')
        request = Request(self.origin + '/rest/v1/rpc/telegram_worker_' + name,
                          data=json.dumps(payload or {}).encode(), method='POST',
                          headers={'Content-Type': 'application/json', 'apikey': self._public_key,
                                   'Authorization': 'Bearer ' + self._worker_key})
        try:
            with self._opener.open(request, timeout=15) as response:
                body = response.read(1024 * 1024 + 1)
                if len(body) > 1024 * 1024:
                    raise BackendError(0)
                return json.loads(body) if body else None
        except HTTPError as error:
            status = error.code
            error.close()
            raise BackendError(status) from None
        except (URLError, TimeoutError, OSError, ValueError):
            # URLs/headers/response bodies never become exception messages.
            raise BackendError(0) from None

    def health(self):
        result = self.rpc('health')
        if not isinstance(result, dict) or result.get('version') != '20261218000400' or result.get('ready') is not True:
            raise BackendError(404)
        return result

    def lease(self, release=False):
        return self.rpc('lease', {'p_worker': self.worker, 'p_release': release}) is True

    def offset(self, next_value=None):
        args = {'p_worker': self.worker}
        if next_value is not None:
            args['p_next'] = next_value
        return self.rpc('offset', args)

    def candidate(self, token, user, chat, label, group):
        return self.rpc('candidate', {'p_worker': self.worker, 'p_token': token,
            'p_user': user, 'p_chat': chat, 'p_label': label, 'p_group': group}) is True

    def tick(self):
        self.rpc('tick', {'p_worker': self.worker})

    def claim(self):
        # Keep the same request UUID if the HTTP reply is lost after PostgreSQL claimed a job.
        with self._claim_lock:
            if self._claim_request is None:
                self._claim_request = str(uuid.uuid4())
            rows = self.rpc('claim', {'p_worker': self.worker, 'p_request': self._claim_request})
            if not isinstance(rows, list):
                raise BackendError(0)
            self._claim_request = None
        return rows[0] if rows else None

    def finish(self, job, result, delay):
        # A retry after a lost response is safe: the job's lease UUID is checked in SQL.
        for attempt in range(3):
            try:
                self.rpc('finish', {'p_worker': self.worker, 'p_id': job['id'], 'p_lease': job['lease'],
                    'p_result': result, 'p_delay': delay})
                return
            except BackendError as error:
                if error.fatal or error.status == 409 or attempt == 2:
                    raise
                if STOP.wait(1 + attempt):
                    raise


def receive_update(backend, api: Telegram, update: dict):
    message = update.get('message') or {}
    text = message.get('text', '')
    command, _, token = text.partition(' ')
    command = command.split('@', 1)[0]
    chat = message.get('chat', {})
    sender = message.get('from', {})
    if sender.get('is_bot') or not TOKEN_PATTERN.fullmatch(token):
        return
    is_group = chat.get('type') in ('group', 'supergroup')
    if command != '/start' or (not is_group and chat.get('type') != 'private'):
        return
    # Telegram's startgroup deep link delivers /start@BotUsername <payload>.
    if is_group:
        try:
            member = api.call('getChatMember', {'chat_id': chat['id'], 'user_id': sender['id']})
        except TelegramError as error:
            if error.code in (400, 403):
                # An inaccessible chat must not poison the entire incoming update queue.
                return
            raise
        if member.get('status') not in ('creator', 'administrator'):
            return
    label = chat.get('title') if is_group else ('@' + sender['username'] if sender.get('username') else sender.get('first_name', 'Telegram'))
    # Activation and its welcome notification commit together in the server outbox.
    backend.candidate(token, sender['id'], chat['id'], label or 'Telegram', is_group)


def poll(backend: Backend, api: Telegram):
    while not STOP.is_set():
        try:
            offset = backend.offset()
            updates = api.call('getUpdates', {'offset': offset, 'timeout': 20,
                                               'allowed_updates': ['message']})
            for update in updates:
                if STOP.is_set():
                    return
                receive_update(backend, api, update)
                backend.offset(update['update_id'] + 1)
        except TelegramError as error:
            if error.code in (401, 409):
                LOG.error('receiver stopped: bot authorization or another polling instance')
                STOP.set()
                return
            if error.code == 429:
                api.rate_limit(error.retry_after)
            LOG.warning('receiver temporary failure code=%d', error.code)
            STOP.wait(max(error.retry_after, 5))
        except BackendError as error:
            if error.fatal or error.status == 409:
                LOG.error('receiver stopped: API authorization/migration/lease code=%d', error.status)
                STOP.set()
                return
            LOG.warning('receiver API temporary failure code=%d', error.status)
            STOP.wait(5)
        except Exception as error:
            LOG.warning('receiver processing failure class=%s', type(error).__name__)
            STOP.wait(5)


def deliver(backend, api: Telegram, job):
    target, body, attempt = job['target'], job['body'], job['attempts']
    result, delay = 'sent', 0
    try:
        for part in split_message(body):
            if not api.send(target, part):
                return
    except TelegramError as error:
        result, delay = retry_policy(error, attempt)
        if result == 'rate_limit':
            api.rate_limit(delay)
        LOG.warning('delivery result=%s code=%d attempt=%d', result, error.code, attempt)
    backend.finish(job, result, delay)


def run(backend: Backend, api: Telegram):
    receiver = None
    have_lease = False
    last_tick = last_lease = 0.0
    try:
        backend.health()
        while not STOP.is_set():
            try:
                if not have_lease or time.monotonic() - last_lease >= 15:
                    if not backend.lease():
                        if have_lease:
                            raise BackendError(409)
                        LOG.info('another worker is active; waiting for lease')
                        STOP.wait(10)
                        continue
                    have_lease = True
                    last_lease = time.monotonic()
                    if receiver is None:
                        receiver = threading.Thread(target=poll, args=(backend, api), daemon=True)
                        receiver.start()
                        LOG.info('worker started; HTTPS API connected')
                if time.monotonic() - last_tick >= 30:
                    backend.tick()
                    last_tick = time.monotonic()
                job = backend.claim()
                HEARTBEAT.touch()
                if job:
                    deliver(backend, api, job)
                else:
                    STOP.wait(3)
            except BackendError as error:
                if error.fatal or error.status == 409:
                    LOG.error('worker stopped: API authorization/migration/lease code=%d', error.status)
                    STOP.set()
                else:
                    LOG.warning('API temporary failure code=%d', error.status)
                    # Stop before our server lease can expire while an old receiver is still polling.
                    if have_lease and time.monotonic() - last_lease > 45:
                        STOP.set()
                    else:
                        STOP.wait(5)
            except RuntimeError:
                LOG.error('worker stopped: Telegram authorization failure')
                STOP.set()
    finally:
        STOP.set()
        if receiver is not None:
            receiver.join(timeout=55)
        # Do not release while a stalled receiver is still processing its last request.
        if have_lease and (receiver is None or not receiver.is_alive()):
            try:
                backend.lease(release=True)
            except BackendError:
                pass


def read_secret(name: str) -> str:
    path = os.environ.get(name + '_FILE')
    value = (Path(path).read_text() if path else os.environ.get(name, '')).strip()
    if not value:
        raise ValueError('Empty secret file: ' + name)
    return value


def main():
    logging.basicConfig(level=logging.INFO, format='%(asctime)s %(levelname)s %(message)s')
    for sig in (signal.SIGTERM, signal.SIGINT):
        signal.signal(sig, lambda *_: STOP.set())
    try:
        api = Telegram(read_secret('TELEGRAM_BOT_TOKEN'))
        identity = api.call('getMe', {})
        names = [identity.get('username', '')] + identity.get('active_usernames', [])
        if 'cdgroupbot' not in [name.lower() for name in names]:
            raise ValueError('Token does not belong to CDGroupBot')
        if api.call('getWebhookInfo', {}).get('url'):
            raise ValueError('Disable the existing webhook before starting long polling')
        backend = Backend(read_secret('CDGROUP_API_URL'), read_secret('CDGROUP_PUBLIC_KEY'), read_secret('CDGROUP_WORKER_KEY'))
        run(backend, api)
    except BackendError as error:
        LOG.error('startup API failure HTTP=%d; check worker key and HTTPS migration', error.status)
        return 1
    except Exception as error:
        LOG.error('startup failed class=%s', type(error).__name__)
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
