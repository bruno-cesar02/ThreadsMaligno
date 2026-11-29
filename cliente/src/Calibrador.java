import java.util.Random;

public class Calibrador
{
    public static class ResultadoCalibragem
    {
        private double[] fracoes;
        private long[] temposServidoresNs;
        private double tempoTotalCalibragemMs;

        public ResultadoCalibragem(double[] fracoes, long[] temposServidoresNs, double tempoTotalCalibragemMs)
        {
            this.fracoes = fracoes;
            this.temposServidoresNs = temposServidoresNs;
            this.tempoTotalCalibragemMs = tempoTotalCalibragemMs;
        }

        public double[] getFracoes()
        {
            return this.fracoes;
        }

        public long[] getTemposServidoresNs()
        {
            return this.temposServidoresNs;
        }

        public double getTempoTotalCalibragemMs()
        {
            return this.tempoTotalCalibragemMs;
        }
    }

    public static ResultadoCalibragem calibrar(String[] ips, int[] portas, int tamanhoAmostra) throws Exception
    {
        if (ips == null || portas == null || ips.length != portas.length || ips.length == 0)
        {
            throw new Exception("Lista de servidores inválida para calibragem.");
        }

        if (tamanhoAmostra < 1000)
        {
            throw new Exception("O tamanho da amostra de calibragem deve ser de pelo menos 1000 bytes.");
        }

        long inicioGeral = System.nanoTime();
        int qtdServidores = ips.length;

        LogCliente.info("Iniciando calibragem com vetor de teste de " + tamanhoAmostra + " bytes em " + qtdServidores + " servidor(es).");

        byte[] vetorTeste = new byte[tamanhoAmostra];
        new Random().nextBytes(vetorTeste);

        long[] temposNs = new long[qtdServidores];
        Exception[] erros = new Exception[qtdServidores];
        Thread[] threads = new Thread[qtdServidores];

        for (int i = 0; i < qtdServidores; i++)
        {
            final int indice = i;
            threads[i] = new Thread(() ->
            {
                Parceiro servidor = null;
                TratadoraDeComunicadoDeDesligamento tratadora = null;
                String idServidor = ips[indice] + ":" + portas[indice];

                try
                {
                    servidor = Main.conectarServidor(ips[indice], portas[indice]);
                    tratadora = new TratadoraDeComunicadoDeDesligamento(servidor, idServidor);
                    tratadora.start();

                    byte[] copia = new byte[tamanhoAmostra];
                    System.arraycopy(vetorTeste, 0, copia, 0, tamanhoAmostra);

                    servidor.receba(new PedidoDeOrdenacao(copia));
                    Comunicado resposta = servidor.envie();

                    if (!(resposta instanceof OrdenacaoPronta))
                    {
                        throw new Exception("Resposta inesperada durante calibragem: " + (resposta == null ? "null" : resposta.getClass().getName()));
                    }

                    OrdenacaoPronta pronta = (OrdenacaoPronta) resposta;
                    temposNs[indice] = Math.max(1L, pronta.getTempoNs());
                    LogCliente.info("Calibragem - Servidor " + idServidor + " ordenou amostra em " + String.format("%.2f", temposNs[indice] / 1_000_000.0) + " ms.");
                }
                catch (Exception e)
                {
                    erros[indice] = new Exception("Falha na calibragem com servidor " + idServidor + ": " + e.getMessage(), e);
                }
                finally
                {
                    if (tratadora != null)
                    {
                        tratadora.encerrarMonitoramento();
                    }
                    if (servidor != null)
                    {
                        try
                        {
                            servidor.receba(new PedidoParaSair());
                            servidor.adeus();
                        }
                        catch (Exception ignored)
                        {
                        }
                    }
                }
            });
            threads[i].start();
        }

        for (int i = 0; i < qtdServidores; i++)
        {
            threads[i].join();
        }

        for (int i = 0; i < qtdServidores; i++)
        {
            if (erros[i] != null)
            {
                LogCliente.erro(erros[i].getMessage());
                throw erros[i];
            }
        }

        double[] velocidades = new double[qtdServidores];
        double somaVelocidades = 0.0;

        for (int i = 0; i < qtdServidores; i++)
        {
            velocidades[i] = 1.0 / (double) temposNs[i];
            somaVelocidades += velocidades[i];
        }

        double[] fracoes = new double[qtdServidores];
        for (int i = 0; i < qtdServidores; i++)
        {
            fracoes[i] = velocidades[i] / somaVelocidades;
            LogCliente.info("Fração calculada para " + ips[i] + ":" + portas[i] + " = " + String.format("%.2f%%", fracoes[i] * 100.0));
        }

        double tempoTotalMs = (System.nanoTime() - inicioGeral) / 1_000_000.0;
        LogCliente.info("Calibragem concluída em " + String.format("%.2f", tempoTotalMs) + " ms.");

        return new ResultadoCalibragem(fracoes, temposNs, tempoTotalMs);
    }
}