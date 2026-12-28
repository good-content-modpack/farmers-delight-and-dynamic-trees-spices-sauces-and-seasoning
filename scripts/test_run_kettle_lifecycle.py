from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from uuid import uuid4

import run_kettle_lifecycle as runner
from kettle_lifecycle import ProtocolError


class KettleRunnerPolicyTest(unittest.TestCase):
    def test_wrong_provider_and_redirected_attempt_fail_before_launcher(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory).absolute()
            attempt = str(uuid4())
            work = root/'build/native-lifecycle'
            work.mkdir(parents=True)
            kc = root/'candidate.jar'
            kc.write_bytes(b'wrong provider')
            with patch.object(runner,'ROOT',root), patch.object(runner,'run_owned_phase') as launch:
                (work/attempt).symlink_to(root/'missing')
                with self.assertRaisesRegex(ProtocolError,'attempt path'):
                    runner.run(attempt,kc)
                (work/attempt).unlink()
                with self.assertRaisesRegex(ProtocolError,'approved KC'):
                    runner.run(attempt,kc)
                launch.assert_not_called()
                self.assertFalse((work/attempt).exists())

    def test_failed_preparation_log_is_exclusive_before_directory_creation(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            attempt = str(uuid4())
            work = root / 'build/native-lifecycle'
            kc = root / 'pinned.jar'
            kc.write_bytes(b'reviewed provider')
            pin = root / 'pin'
            pin.write_text(runner.digest(kc))
            log = work / f'{attempt}.prepare.gradle.log'
            with patch.object(runner, 'ROOT', root), patch.object(runner, 'KC_PIN_FILE', pin), \
                    patch.object(runner.subprocess, 'Popen', side_effect=OSError('synthetic launch failure')) as launch:
                with self.assertRaisesRegex(OSError, 'synthetic launch failure'):
                    runner.run(attempt, kc)
                self.assertFalse((work / attempt).exists())
                self.assertTrue(log.is_file())
                log.write_bytes(b'first failure evidence\n')
                with self.assertRaises(FileExistsError):
                    runner.run(attempt, kc)
                self.assertEqual(log.read_bytes(), b'first failure evidence\n')
                launch.assert_called_once()

    def test_only_exact_observed_exited_pid_and_start_time_are_authoritative(self):
        proof = {'pid':123, 'processStart':'1970-01-01T00:16:42Z'}
        self.assertEqual((123,200), runner.verify_exit_identity(proof,{(123,200):True},{},1000,100))
        for reported, observed, active in (
            (proof,{},{}), (proof,{(123,200):True},{124:300}),
            ({**proof,'pid':124},{(123,200):True},{}),
            ({**proof,'processStart':'1970-01-01T00:16:43Z'},{(123,200):True},{}),
            (proof,{(123,200):True,(124,300):True},{}),
        ):
            with self.assertRaises(ProtocolError):
                runner.verify_exit_identity(reported,observed,active,1000,100)


if __name__ == '__main__':
    unittest.main()
